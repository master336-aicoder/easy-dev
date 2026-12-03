package com.lc.base.auth;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LoginLogMapper {

    @Insert("""
            INSERT INTO lc_login_log (tenant_id, username, success, message, ip, user_agent)
            VALUES (#{tenantId}, #{username}, #{success}, #{message}, #{ip}, #{userAgent})
            """)
    int insert(@Param("tenantId") Long tenantId,
               @Param("username") String username,
               @Param("success") Integer success,
               @Param("message") String message,
               @Param("ip") String ip,
               @Param("userAgent") String userAgent);
}