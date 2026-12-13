package com.isoftstone.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isoftstone.audit.domain.AuditEvent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AuditEventMapper extends BaseMapper<AuditEvent> {
}
