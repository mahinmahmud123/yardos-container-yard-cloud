package com.isoftstone.driver.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.isoftstone.driver.domain.DriverInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface DriverInfoMapper extends BaseMapper<DriverInfo> {

    /**
     * Atomic capacity claim. The WHERE clause is the business rule: the driver
     * must be AVAILABLE, qualified today, and below the active-load ceiling.
     */
    @Update("""
            UPDATE driver_info
               SET active_loads = active_loads + 1,
                   status = CASE WHEN active_loads + 1 >= max_loads THEN 'ON_TRIP' ELSE 'AVAILABLE' END,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE driver_code = #{driverCode}
               AND status = 'AVAILABLE'
               AND active_loads < max_loads
               AND qualification_expiry >= CURRENT_DATE
            """)
    int assign(@Param("driverCode") String driverCode);

    @Update("""
            UPDATE driver_info
               SET active_loads = CASE WHEN active_loads > 0 THEN active_loads - 1 ELSE 0 END,
                   status = CASE WHEN status = 'ON_TRIP' THEN 'AVAILABLE' ELSE status END,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE driver_code = #{driverCode}
               AND active_loads > 0
            """)
    int release(@Param("driverCode") String driverCode);
}
