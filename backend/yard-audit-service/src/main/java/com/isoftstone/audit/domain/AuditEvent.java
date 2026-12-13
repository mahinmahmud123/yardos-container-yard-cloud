package com.isoftstone.audit.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("audit_event")
public class AuditEvent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String eventNo;
    private String actor;
    private String action;
    private String entityType;
    private String entityId;
    private String result;
    private String detail;
    private String source;
    private Integer instancePort;
    private LocalDateTime createdAt;
}
