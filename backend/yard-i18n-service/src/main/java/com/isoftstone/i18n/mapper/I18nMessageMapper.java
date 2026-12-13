package com.isoftstone.i18n.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isoftstone.i18n.domain.I18nMessage;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface I18nMessageMapper extends BaseMapper<I18nMessage> {
}
