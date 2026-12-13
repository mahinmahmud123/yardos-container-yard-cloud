package com.isoftstone.i18n.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("i18n_message")
public class I18nMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String messageCode;
    private String lang;
    private String template;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
