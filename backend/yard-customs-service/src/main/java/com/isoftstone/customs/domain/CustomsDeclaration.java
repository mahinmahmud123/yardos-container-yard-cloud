package com.isoftstone.customs.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customs_declaration")
public class CustomsDeclaration {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String containerNo;
    private String status;
    private String declarationNo;
    private String customsOffice;
    private String remarks;
    private LocalDateTime checkedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
