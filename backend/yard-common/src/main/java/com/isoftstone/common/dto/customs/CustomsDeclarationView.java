package com.isoftstone.common.dto.customs;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomsDeclarationView implements Serializable {
    private Long id;
    private String containerNo;
    private String status;
    private String declarationNo;
    private String customsOffice;
    private String remarks;
    private LocalDateTime checkedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer instancePort;
}
