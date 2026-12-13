package com.isoftstone.notification.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("notification")
public class Notification {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String messageCode;
    private String paramsJson;
    private String targetRole;
    private String entityType;
    private String entityId;
    private String actor;
    private Boolean readFlag;
    private LocalDateTime createdAt;
}
