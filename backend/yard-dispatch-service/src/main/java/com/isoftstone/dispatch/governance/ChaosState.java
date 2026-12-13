package com.isoftstone.dispatch.governance;

import lombok.Data;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Demo-only fault injection used by the Governance Lab.
 *
 * <p>The default phase fails before any remote call. The
 * {@code after-driver-claim} phase fails after the driver has been claimed but
 * before the container gate-out, which exercises the compensation path.</p>
 */
@Data
@Component
public class ChaosState {

    public static final String PHASE_BEFORE_CLAIM = "before-claim";
    public static final String PHASE_AFTER_DRIVER_CLAIM = "after-driver-claim";

    private final AtomicBoolean forcedFailure = new AtomicBoolean(false);
    private volatile String phase = PHASE_BEFORE_CLAIM;
    private volatile String reason = "Simulated downstream outage for Sentinel fallback demo";

    public boolean isEnabled() {
        return forcedFailure.get();
    }

    public void setEnabled(boolean enabled) {
        forcedFailure.set(enabled);
    }

    public boolean isBeforeClaim() {
        return PHASE_BEFORE_CLAIM.equals(phase);
    }

    public boolean isAfterDriverClaim() {
        return PHASE_AFTER_DRIVER_CLAIM.equals(phase);
    }
}
