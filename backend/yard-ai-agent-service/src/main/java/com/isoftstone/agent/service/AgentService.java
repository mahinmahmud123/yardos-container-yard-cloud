package com.isoftstone.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.isoftstone.agent.client.AuditRecorder;
import com.isoftstone.agent.client.DispatchClient;
import com.isoftstone.agent.config.AgentRuntimeConfig;
import com.isoftstone.agent.config.InstanceInfo;
import com.isoftstone.agent.domain.AgentProposal;
import com.isoftstone.agent.mapper.AgentProposalMapper;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.dto.agent.AgentChatResponse;
import com.isoftstone.common.dto.agent.AgentConfirmResponse;
import com.isoftstone.common.dto.agent.AgentProposalView;
import com.isoftstone.common.dto.agent.AgentToolTrace;
import com.isoftstone.common.dto.agent.AgentToolView;
import com.isoftstone.common.dto.container.ContainerView;
import com.isoftstone.common.dto.customs.CustomsCheckResponse;
import com.isoftstone.common.dto.dispatch.DispatchRequest;
import com.isoftstone.common.dto.dispatch.DispatchResult;
import com.isoftstone.common.dto.driver.DriverView;
import com.isoftstone.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private static final DateTimeFormatter PROPOSAL_TS = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Pattern CONTAINER_PATTERN = Pattern.compile("\\b([A-Z]{4}\\d{7})\\b");
    private static final Pattern DRIVER_PATTERN = Pattern.compile("\\b(DRV-\\d{4})\\b");
    private static final Pattern DISTANCE_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*km", Pattern.CASE_INSENSITIVE);
    private static final AtomicInteger SEQUENCE = new AtomicInteger(500);
    private static final int MAX_TOOL_STEPS = 3;

    private static final List<AgentToolView> TOOLS = List.of(
            AgentToolView.builder().name("get_yard_summary").descriptionKey("agentToolGetYardSummary")
                    .args(List.of()).build(),
            AgentToolView.builder().name("list_containers").descriptionKey("agentToolListContainers")
                    .args(List.of("status")).build(),
            AgentToolView.builder().name("list_available_drivers").descriptionKey("agentToolListDrivers")
                    .args(List.of()).build(),
            AgentToolView.builder().name("check_customs").descriptionKey("agentToolCheckCustoms")
                    .args(List.of("containerNo")).build(),
            AgentToolView.builder().name("estimate_charge").descriptionKey("agentToolEstimateCharge")
                    .args(List.of("distanceKm", "weightKg")).build(),
            AgentToolView.builder().name("propose_dispatch").descriptionKey("agentToolProposeDispatch")
                    .args(List.of("containerNo", "driverCode")).build(),
            AgentToolView.builder().name("get_container_detail").descriptionKey("agentToolContainerDetail")
                    .args(List.of("containerNo")).build(),
            AgentToolView.builder().name("list_customs_declarations").descriptionKey("agentToolCustomsList")
                    .args(List.of()).build(),
            AgentToolView.builder().name("list_billing_charges").descriptionKey("agentToolBillingCharges")
                    .args(List.of()).build(),
            AgentToolView.builder().name("get_billing_stats").descriptionKey("agentToolBillingStats")
                    .args(List.of()).build(),
            AgentToolView.builder().name("get_audit_events").descriptionKey("agentToolAuditEvents")
                    .args(List.of()).build()
    );
    private static final List<String> PLANNER_TOOLS = List.of(
            "get_yard_summary", "list_containers", "list_available_drivers",
            "check_customs", "estimate_charge", "propose_dispatch");

    private final ToolService toolService;
    private final LlmClient llmClient;
    private final DispatchClient dispatchClient;
    private final AgentProposalMapper proposalMapper;
    private final AgentRuntimeConfig runtimeConfig;
    private final InstanceInfo instanceInfo;
    private final AuditRecorder auditRecorder;

    private record ChatOutcome(String reply, String replyKey, Map<String, Object> replyArgs,
                               AgentProposalView proposal, List<AgentToolTrace> tools) {
    }

    public List<AgentToolView> tools() {
        return TOOLS;
    }

    public AgentChatResponse chat(String message, String acceptLanguage) {
        long started = System.currentTimeMillis();
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            throw BizException.badRequest("Message is required");
        }
        String language = languageName(acceptLanguage);
        List<AgentToolView> plannerTools = TOOLS.stream().filter(t -> PLANNER_TOOLS.contains(t.getName())).toList();
        Optional<LlmClient.Plan> plan = llmClient.plan(text, language, plannerTools);
        String mode = plan.isPresent() ? "llm" : "rule-based";
        String intent = plan.map(LlmClient.Plan::getTool).orElseGet(() -> detectIntent(text));
        String containerNo = plan.map(LlmClient.Plan::getContainerNo)
                .filter(v -> v != null && !v.isBlank())
                .orElseGet(() -> extract(CONTAINER_PATTERN, text));
        String driverCode = plan.map(LlmClient.Plan::getDriverCode)
                .filter(v -> v != null && !v.isBlank())
                .orElseGet(() -> extract(DRIVER_PATTERN, text));

        List<AgentToolTrace> trace = new ArrayList<>();
        String replyKey;
        Map<String, Object> args = new LinkedHashMap<>();
        String reply;
        AgentProposalView proposal = null;

        switch (intent) {
            case "list_containers" -> {
                ToolService.ToolOutcome outcome = toolService.listContainers(null);
                trace.add(toTrace(outcome));
                if (!outcome.ok()) {
                    replyKey = "agentReplyToolFailed";
                    args = Map.of("tool", outcome.tool());
                    reply = "Tool " + outcome.tool() + " failed: " + outcome.detail();
                } else {
                    @SuppressWarnings("unchecked")
                    List<ContainerView> containers = (List<ContainerView>) outcome.data();
                    long inYard = containers.stream().filter(c -> "IN_YARD".equalsIgnoreCase(c.getStatus())).count();
                    replyKey = "agentReplyContainers";
                    args = Map.of("count", containers.size(), "inYard", inYard);
                    reply = containers.size() + " containers, " + inYard + " in yard.";
                }
            }
            case "list_available_drivers" -> {
                ToolService.ToolOutcome outcome = toolService.availableDrivers();
                trace.add(toTrace(outcome));
                if (!outcome.ok()) {
                    replyKey = "agentReplyToolFailed";
                    args = Map.of("tool", outcome.tool());
                    reply = "Tool " + outcome.tool() + " failed: " + outcome.detail();
                } else {
                    @SuppressWarnings("unchecked")
                    List<DriverView> drivers = (List<DriverView>) outcome.data();
                    String best = drivers.isEmpty() ? "-" : drivers.get(0).getDriverCode();
                    replyKey = "agentReplyDrivers";
                    args = Map.of("count", drivers.size(), "best", best);
                    reply = drivers.size() + " qualified drivers are available; best rating is " + best + ".";
                }
            }
            case "check_customs" -> {
                if (containerNo == null) {
                    replyKey = "agentReplyNoContainer";
                    reply = "Give me a container number such as MSKU1234567.";
                } else {
                    ToolService.ToolOutcome outcome = toolService.checkCustoms(containerNo);
                    trace.add(toTrace(outcome));
                    if (!outcome.ok() || !(outcome.data() instanceof CustomsCheckResponse check)) {
                        replyKey = "agentReplyToolFailed";
                        args = Map.of("tool", outcome.tool());
                        reply = "Customs check failed: " + outcome.detail();
                    } else {
                        replyKey = check.isAllowed() ? "agentReplyCustoms" : "agentReplyCustomsBlocked";
                        args = Map.of("containerNo", containerNo,
                                "status", check.getStatus() == null ? "-" : check.getStatus(),
                                "reasonCode", check.getReasonCode() == null ? "-" : check.getReasonCode());
                        reply = "Customs for " + containerNo + ": " + check.getStatus() + " (" + check.getReasonCode() + ").";
                    }
                }
            }
            case "estimate_charge" -> {
                ContainerView container = findContainer(containerNo);
                int weight = container == null || container.getWeightKg() == null ? 0 : container.getWeightKg();
                BigDecimal distance = parseDistance(text);
                ToolService.ToolOutcome outcome = toolService.estimateCharge(distance, weight);
                trace.add(toTrace(outcome));
                if (!outcome.ok() || !(outcome.data() instanceof Map<?, ?> quote)) {
                    replyKey = "agentReplyToolFailed";
                    args = Map.of("tool", outcome.tool());
                    reply = "Charge estimate failed: " + outcome.detail();
                } else {
                    replyKey = "agentReplyCharge";
                    args = Map.of("amount", quote.get("totalAmount"), "currency", quote.get("currency"),
                            "distanceKm", distance);
                    reply = "Estimated charge: " + quote.get("totalAmount") + " " + quote.get("currency") + ".";
                }
            }
            case "propose_dispatch" -> {
                ChatOutcome outcome = propose(text, containerNo, driverCode, mode);
                trace.addAll(outcome.tools());
                replyKey = outcome.replyKey();
                args = outcome.replyArgs();
                reply = outcome.reply();
                proposal = outcome.proposal();
            }
            default -> {
                ToolService.ToolOutcome outcome = toolService.yardSummary();
                trace.add(toTrace(outcome));
                if (outcome.ok() && outcome.data() instanceof com.isoftstone.common.dto.dispatch.DashboardSummary summary) {
                    long total = summary.getContainerStats() == null ? 0 : summary.getContainerStats().getTotal();
                    long inYard = summary.getContainerStats() == null ? 0 : summary.getContainerStats().getInYard();
                    long drivers = summary.getDriverStats() == null ? 0 : summary.getDriverStats().getAvailable();
                    replyKey = "agentReplySummary";
                    args = Map.of("containers", total, "inYard", inYard, "drivers", drivers);
                    reply = total + " containers (" + inYard + " in yard), " + drivers + " drivers available.";
                } else {
                    replyKey = "agentReplyToolFailed";
                    args = Map.of("tool", outcome.tool());
                    reply = "Yard summary failed: " + outcome.detail();
                }
            }
        }

        String assist = null;
        if (wantsDispatch(text) && proposal == null && !"propose_dispatch".equals(intent)) {
            boolean deterministic = !"llm".equals(mode);
            for (int step = 1; step < runtimeConfig.getMaxSteps() && proposal == null; step++) {
                Optional<LlmClient.Plan> followUp = deterministic
                        ? Optional.empty()
                        : llmClient.plan(text + " You must now call propose_dispatch.", language, TOOLS);
                boolean modelPickedProposal = followUp
                        .map(LlmClient.Plan::getTool)
                        .filter("propose_dispatch"::equals)
                        .isPresent();
                if (!modelPickedProposal) {
                    deterministic = true;
                }
                String nextContainer = followUp.map(LlmClient.Plan::getContainerNo)
                        .filter(v -> v != null && !v.isBlank()).orElse(containerNo);
                String nextDriver = followUp.map(LlmClient.Plan::getDriverCode)
                        .filter(v -> v != null && !v.isBlank()).orElse(driverCode);
                ChatOutcome continued = propose(text, nextContainer, nextDriver, mode);
                trace.addAll(continued.tools());
                if (continued.proposal() != null) {
                    replyKey = continued.replyKey();
                    args = continued.replyArgs();
                    reply = continued.reply();
                    proposal = continued.proposal();
                    if (deterministic) {
                        trace.add(AgentToolTrace.builder().tool("rule assist").status("OK")
                                .detail("deterministic proposer used because the model returned no proposal")
                                .ms(0).build());
                        if ("llm".equals(mode)) {
                            assist = "rules";
                        }
                    }
                } else if (deterministic) {
                    break;
                }
            }
        }

        AgentChatResponse response = AgentChatResponse.builder()
                .reply(reply)
                .replyKey(replyKey)
                .replyArgs(args)
                .mode(mode)
                .assist(assist)
                .language(language)
                .tools(trace)
                .proposal(proposal)
                .elapsedMs(System.currentTimeMillis() - started)
                .instancePort(instanceInfo.getPort())
                .build();
        auditRecorder.record("AGENT_CHAT", "PROPOSAL",
                proposal == null ? "-" : proposal.getProposalNo(), "SUCCESS",
                "mode=" + mode + "; intent=" + intent + "; tools=" + trace.size());
        return response;
    }

    private ChatOutcome propose(String message, String requestedContainer, String requestedDriver, String mode) {
        List<AgentToolTrace> trace = new ArrayList<>();

        ToolService.ToolOutcome containerOutcome = toolService.listContainers("IN_YARD");
        trace.add(toTrace(containerOutcome));
        if (!containerOutcome.ok()) {
            return new ChatOutcome("Container lookup failed: " + containerOutcome.detail(),
                    "agentReplyToolFailed", Map.of("tool", containerOutcome.tool()), null, trace);
        }
        @SuppressWarnings("unchecked")
        List<ContainerView> containers = (List<ContainerView>) containerOutcome.data();
        ContainerView container = chooseContainer(containers, requestedContainer);
        if (container == null) {
            if (requestedContainer != null) {
                return new ChatOutcome("Container " + requestedContainer + " is not eligible for dispatch.",
                        "agentReplyContainerNotEligible",
                        Map.of("containerNo", requestedContainer, "status", statusOf(containers, requestedContainer)),
                        null, trace);
            }
            return new ChatOutcome("No eligible container is in the yard right now.",
                    "agentReplyNoContainer", Map.of(), null, trace);
        }

        ToolService.ToolOutcome driverOutcome = toolService.availableDrivers();
        trace.add(toTrace(driverOutcome));
        if (!driverOutcome.ok()) {
            return new ChatOutcome("Driver lookup failed: " + driverOutcome.detail(),
                    "agentReplyToolFailed", Map.of("tool", driverOutcome.tool()), null, trace);
        }
        @SuppressWarnings("unchecked")
        List<DriverView> drivers = (List<DriverView>) driverOutcome.data();
        DriverView driver = chooseDriver(drivers, requestedDriver);
        Map<String, Object> driverReasonArgs = new LinkedHashMap<>();
        driverReasonArgs.put("rating", driver == null || driver.getRating() == null ? "-" : driver.getRating());
        driverReasonArgs.put("loads", driver == null || driver.getActiveLoads() == null ? 0 : driver.getActiveLoads());
        driverReasonArgs.put("max", driver == null || driver.getMaxLoads() == null ? 0 : driver.getMaxLoads());
        driverReasonArgs.put("count", drivers.size());
        if (driver == null) {
            return new ChatOutcome("No qualified driver is free; release a driver and try again.",
                    "agentReplyNoDriver", Map.of(), null, trace);
        }

        ToolService.ToolOutcome customsOutcome = toolService.checkCustoms(container.getContainerNo());
        trace.add(toTrace(customsOutcome));
        if (!customsOutcome.ok() || !(customsOutcome.data() instanceof CustomsCheckResponse check)) {
            return new ChatOutcome("Customs check failed: " + customsOutcome.detail(),
                    "agentReplyToolFailed", Map.of("tool", customsOutcome.tool()), null, trace);
        }
        if (!check.isAllowed()) {
            return new ChatOutcome("Container " + container.getContainerNo() + " is blocked by customs ("
                    + check.getReasonCode() + ").",
                    "agentReplyCustomsBlocked",
                    Map.of("containerNo", container.getContainerNo(),
                            "status", check.getStatus() == null ? "-" : check.getStatus(),
                            "reasonCode", check.getReasonCode() == null ? "-" : check.getReasonCode()),
                    null, trace);
        }

        BigDecimal distance = parseDistance(message);
        int weight = container.getWeightKg() == null ? 0 : container.getWeightKg();
        ToolService.ToolOutcome quoteOutcome = toolService.estimateCharge(distance, weight);
        trace.add(toTrace(quoteOutcome));
        BigDecimal amount = null;
        String currency = null;
        Map<String, Object> breakdown = null;
        if (quoteOutcome.ok() && quoteOutcome.data() instanceof Map<?, ?> quote) {
            Object total = quote.get("totalAmount");
            amount = total == null ? null : new BigDecimal(total.toString()).setScale(2, RoundingMode.HALF_UP);
            currency = quote.get("currency") == null ? null : quote.get("currency").toString();
            breakdown = new LinkedHashMap<>();
            for (String key : List.of("baseFee", "distanceFee", "weightSurcharge", "totalAmount", "currency")) {
                if (quote.get(key) != null) {
                    breakdown.put(key, quote.get(key));
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        AgentProposal proposal = new AgentProposal();
        proposal.setProposalNo("AP-" + now.format(PROPOSAL_TS) + "-"
                + SEQUENCE.updateAndGet(i -> i >= 9999 ? 500 : i + 1));
        proposal.setContainerNo(container.getContainerNo());
        proposal.setDriverCode(driver.getDriverCode());
        proposal.setDriverName(driver.getName());
        proposal.setDestination("Ningbo Port Terminal 2");
        proposal.setConsignee("YardOS demo consignee");
        proposal.setDistanceKm(distance);
        proposal.setPriority("NORMAL");
        proposal.setRequiredClearance(runtimeConfig.getMinClearance());
        proposal.setEstimatedCharge(amount);
        proposal.setCurrency(currency);
        proposal.setStatus("PROPOSED");
        proposal.setMode(mode);
        proposal.setCreatedAt(now);
        proposalMapper.insert(proposal);

        trace.add(AgentToolTrace.builder()
                .tool("propose_dispatch").status("OK").detail(proposal.getProposalNo()).ms(0).build());

        Map<String, Object> args = new LinkedHashMap<>();
        args.put("containerNo", proposal.getContainerNo());
        args.put("driverCode", proposal.getDriverCode());
        args.put("amount", amount == null ? "-" : amount);
        args.put("currency", currency == null ? "-" : currency);
        return new ChatOutcome("Proposal " + proposal.getProposalNo() + ": " + proposal.getContainerNo()
                + " with " + proposal.getDriverCode() + ". Confirm before dispatch.",
                "agentReplyProposal", args,
                toView(proposal, "agentWhyDriver", driverReasonArgs, breakdown), trace);
    }

    @Transactional
    public AgentConfirmResponse confirm(String proposalNo, String decision) {
        AgentProposal proposal = findByNo(proposalNo);
        if (proposal == null) {
            throw BizException.notFound("Proposal " + proposalNo + " was not found");
        }
        if (!"PROPOSED".equals(proposal.getStatus())) {
            throw BizException.conflict("Proposal " + proposalNo + " is already " + proposal.getStatus());
        }
        String normalized = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();
        if (normalized.startsWith("REJECT")) {
            updateDecision(proposal, "REJECTED", null, now);
            auditRecorder.record("AGENT_REJECTED", "PROPOSAL", proposalNo, "SUCCESS",
                    "container=" + proposal.getContainerNo() + "; driver=" + proposal.getDriverCode());
            return AgentConfirmResponse.builder()
                    .proposalNo(proposalNo).decision("REJECTED").status("REJECTED")
                    .message("Proposal rejected by the operator").build();
        }
        if (!normalized.startsWith("CONFIRM") && !normalized.startsWith("APPROVE")) {
            throw BizException.badRequest("Unsupported decision: " + decision);
        }

        DispatchRequest request = DispatchRequest.builder()
                .containerNo(proposal.getContainerNo())
                .driverCode(proposal.getDriverCode())
                .destination(proposal.getDestination())
                .consignee(proposal.getConsignee())
                .distanceKm(proposal.getDistanceKm())
                .priority(proposal.getPriority())
                .requiredClearance(proposal.getRequiredClearance())
                .build();
        Result<DispatchResult> result;
        try {
            result = dispatchClient.create(request);
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw BizException.unavailable("Dispatch call failed after confirmation: " + ex.getMessage());
        }
        if (result == null || !result.isSuccess()) {
            throw new BizException(result == null ? 503 : result.getCode(),
                    "Dispatch rejected the confirmed proposal: " + (result == null ? "no response" : result.getMessage()));
        }
        DispatchResult dispatch = result.getData();
        String orderNo = dispatch == null || dispatch.getOrder() == null ? null : dispatch.getOrder().getOrderNo();
        updateDecision(proposal, "CONFIRMED", orderNo, now);
        auditRecorder.record("AGENT_CONFIRMED", "PROPOSAL", proposalNo, "SUCCESS",
                "order=" + orderNo + "; container=" + proposal.getContainerNo());
        return AgentConfirmResponse.builder()
                .proposalNo(proposalNo).decision("CONFIRMED").status("CONFIRMED")
                .orderNo(orderNo).dispatch(dispatch)
                .message("Proposal confirmed and dispatched").build();
    }

    public List<AgentProposalView> proposals(int limit) {
        int size = Math.min(Math.max(limit, 1), 50);
        return proposalMapper.selectList(new LambdaQueryWrapper<AgentProposal>()
                        .orderByDesc(AgentProposal::getId)
                        .last("LIMIT " + size))
                .stream().map(this::toView).toList();
    }

    public Map<String, Object> stats() {
        List<AgentProposal> all = proposalMapper.selectList(null);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", all.size());
        data.put("proposed", all.stream().filter(p -> "PROPOSED".equals(p.getStatus())).count());
        data.put("confirmed", all.stream().filter(p -> "CONFIRMED".equals(p.getStatus())).count());
        data.put("rejected", all.stream().filter(p -> "REJECTED".equals(p.getStatus())).count());
        data.put("tools", TOOLS.size());
        data.put("model", runtimeConfig.getLlmModel());
        data.put("maxSteps", runtimeConfig.getMaxSteps());
        data.put("llmConfigured", runtimeConfig.llmConfigured());
        data.put("mode", runtimeConfig.llmConfigured() ? "llm" : "rule-based");
        data.put("instancePort", instanceInfo.getPort());
        data.put("generatedAt", LocalDateTime.now().toString());
        return data;
    }

    @Transactional
    public int resetDemoState() {
        int deleted = proposalMapper.delete(new LambdaQueryWrapper<AgentProposal>()
                .ne(AgentProposal::getProposalNo, "AP-SEED-0001")
                .ne(AgentProposal::getProposalNo, "AP-SEED-0002"));
        proposalMapper.update(null, new LambdaUpdateWrapper<AgentProposal>()
                .eq(AgentProposal::getProposalNo, "AP-SEED-0002")
                .set(AgentProposal::getStatus, "PROPOSED")
                .set(AgentProposal::getOrderNo, null)
                .set(AgentProposal::getDecidedAt, null));
        log.info("Reset {} agent proposals on instance {}", deleted, instanceInfo.getPort());
        return deleted;
    }

    private ContainerView chooseContainer(List<ContainerView> containers, String requested) {
        if (requested != null) {
            return containers.stream()
                    .filter(c -> requested.equalsIgnoreCase(c.getContainerNo()))
                    .filter(this::dispatchable)
                    .findFirst().orElse(null);
        }
        return containers.stream().filter(this::dispatchable)
                .sorted(Comparator.comparing(ContainerView::getContainerNo))
                .findFirst().orElse(null);
    }

    private boolean dispatchable(ContainerView container) {
        boolean inYard = "IN_YARD".equalsIgnoreCase(container.getStatus());
        int weight = container.getWeightKg() == null ? 0 : container.getWeightKg();
        int max = container.getMaxWeightKg() == null ? Integer.MAX_VALUE : container.getMaxWeightKg();
        double clearance = container.getClearanceMeters() == null ? 0.0 : container.getClearanceMeters().doubleValue();
        return inYard && weight <= max && clearance >= runtimeConfig.getMinClearance();
    }

    private DriverView chooseDriver(List<DriverView> drivers, String requested) {
        if (requested != null) {
            DriverView match = drivers.stream()
                    .filter(d -> requested.equalsIgnoreCase(d.getDriverCode()))
                    .findFirst().orElse(null);
            if (match != null) {
                return match;
            }
        }
        return drivers.stream()
                .max(Comparator.comparing(DriverView::getRating,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);
    }

    private ContainerView findContainer(String containerNo) {
        if (containerNo == null) {
            return null;
        }
        ToolService.ToolOutcome outcome = toolService.listContainers("ALL");
        if (outcome.ok() && outcome.data() instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof ContainerView view && containerNo.equalsIgnoreCase(view.getContainerNo())) {
                    return view;
                }
            }
        }
        return null;
    }

    private String statusOf(List<ContainerView> containers, String containerNo) {
        return containers.stream()
                .filter(c -> containerNo.equalsIgnoreCase(c.getContainerNo()))
                .map(ContainerView::getStatus)
                .findFirst().orElse("UNKNOWN");
    }

    private AgentProposal findByNo(String proposalNo) {
        if (proposalNo == null || proposalNo.isBlank()) {
            return null;
        }
        return proposalMapper.selectOne(new LambdaQueryWrapper<AgentProposal>()
                .eq(AgentProposal::getProposalNo, proposalNo.trim().toUpperCase(Locale.ROOT)));
    }

    private void updateDecision(AgentProposal proposal, String status, String orderNo, LocalDateTime now) {
        proposalMapper.update(null, new LambdaUpdateWrapper<AgentProposal>()
                .eq(AgentProposal::getId, proposal.getId())
                .set(AgentProposal::getStatus, status)
                .set(AgentProposal::getOrderNo, orderNo)
                .set(AgentProposal::getDecidedAt, now));
        proposal.setStatus(status);
        proposal.setOrderNo(orderNo);
        proposal.setDecidedAt(now);
    }

    private AgentProposalView toView(AgentProposal proposal) {
        return toView(proposal, null, null, null);
    }

    private AgentProposalView toView(AgentProposal proposal, String driverReasonKey,
                                     Map<String, Object> driverReasonArgs, Map<String, Object> chargeBreakdown) {
        return AgentProposalView.builder()
                .proposalNo(proposal.getProposalNo())
                .containerNo(proposal.getContainerNo())
                .driverCode(proposal.getDriverCode())
                .driverName(proposal.getDriverName())
                .destination(proposal.getDestination())
                .consignee(proposal.getConsignee())
                .distanceKm(proposal.getDistanceKm())
                .priority(proposal.getPriority())
                .requiredClearance(proposal.getRequiredClearance())
                .estimatedCharge(proposal.getEstimatedCharge())
                .currency(proposal.getCurrency())
                .status(proposal.getStatus())
                .mode(proposal.getMode())
                .driverReasonKey(driverReasonKey)
                .driverReasonArgs(driverReasonArgs)
                .chargeBreakdown(chargeBreakdown)
                .orderNo(proposal.getOrderNo())
                .createdAt(proposal.getCreatedAt())
                .decidedAt(proposal.getDecidedAt())
                .build();
    }

    private AgentToolTrace toTrace(ToolService.ToolOutcome outcome) {
        return AgentToolTrace.builder()
                .tool(outcome.tool())
                .status(outcome.ok() ? "OK" : "FAILED")
                .detail(outcome.detail())
                .build();
    }

    private BigDecimal parseDistance(String text) {
        Matcher matcher = DISTANCE_PATTERN.matcher(text == null ? "" : text);
        if (matcher.find()) {
            return new BigDecimal(matcher.group(1));
        }
        return BigDecimal.valueOf(runtimeConfig.getDefaultDistanceKm());
    }

    private String extract(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text == null ? "" : text.toUpperCase(Locale.ROOT));
        return matcher.find() ? matcher.group(1) : null;
    }

    private String detectIntent(String message) {
        String text = message.toLowerCase(Locale.ROOT);
        if (containsAny(text, "dispatch", "assign", "send ", "调度", "分配", "ডিসপ্যাচ", "toewijzen", "voorstel",
                "zuweisen", "disposition", "répartir", "expédition", "despachar", "despacho", "repartir")) {
            return "propose_dispatch";
        }
        if (containsAny(text, "customs", "clearance", "海关", "крит", "কাস্টমস", "douane", "douan", "zoll", "aduana",
                "aduan", "alfândega", "aduaneir")) {
            return "check_customs";
        }
        if (containsAny(text, "driver", "司机", "চালক", "ড্রাইভার", "chauffeur", "fahrer", "conductor", "motorista")) {
            return "list_available_drivers";
        }
        if (containsAny(text, "container", "inventory", "yard stock", "箱", "कंटेनर", "কন্টেইনার", "conteneur",
                "contenedor", "contêiner")) {
            return "list_containers";
        }
        if (containsAny(text, "charge", "cost", "fee", "price", "费用", "कीमत", "খরচ", "tarif", "kosten", "coût",
                "costo", "custo")) {
            return "estimate_charge";
        }
        return "get_yard_summary";
    }

    private boolean wantsDispatch(String message) {
        String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
        return containsAny(text,
                "dispatch", "assign", "send ", "deliver", "propose a dispatch",
                "\u8c03\u5ea6", "\u6d3e\u8f66", "\u6d3e\u5355", "\u5b89\u6392", "\u53d1\u9001", "\u8fd0\u8f93",
                "\u09aa\u09cd\u09b0\u09c7\u09b0\u09a3", "\u09a1\u09bf\u09b8\u09aa\u09cd\u09af\u09be\u099a", "\u09aa\u09be\u09a0\u09be\u09a8\u09cb",
                "toewijzen", "verzenden", "sturen", "opdracht",
                "zuweisen", "senden", "versenden", "disponieren", "auftrag",
                "exp\u00e9dier", "r\u00e9partir", "envoyer", "affecter", "expedition",
                "despachar", "enviar", "asignar", "repartir",
                "atribuir", "expedir");
    }

    private boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private String languageName(String acceptLanguage) {
        String tag = acceptLanguage == null ? "en" : acceptLanguage.split(",")[0].trim().toLowerCase(Locale.ROOT);
        if (tag.startsWith("zh")) {
            return "Chinese";
        }
        if (tag.startsWith("bn")) {
            return "Bengali";
        }
        if (tag.startsWith("nl")) {
            return "Dutch";
        }
        if (tag.startsWith("de")) {
            return "German";
        }
        if (tag.startsWith("fr")) {
            return "French";
        }
        if (tag.startsWith("es")) {
            return "Spanish";
        }
        if (tag.startsWith("pt")) {
            return "Portuguese";
        }
        return "English";
    }
}
