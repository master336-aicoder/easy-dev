package com.lc.base.auth;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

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

    @Select("""
            <script>
            SELECT id, username, success, message, ip, user_agent, created_at
              FROM lc_login_log
             WHERE tenant_id = #{tenantId}
            <if test="keyword != null and keyword != ''">
               AND (username LIKE CONCAT('%', #{keyword}, '%')
                    OR ip LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="success != null">
               AND success = #{success}
            </if>
             ORDER BY id DESC
             LIMIT #{offset}, #{size}
            </script>
            """)
    List<LoginLogRow> page(@Param("tenantId") Long tenantId,
                           @Param("keyword") String keyword,
                           @Param("success") Integer success,
                           @Param("offset") int offset,
                           @Param("size") int size);

    @Select("""
            <script>
            SELECT COUNT(1)
              FROM lc_login_log
             WHERE tenant_id = #{tenantId}
            <if test="keyword != null and keyword != ''">
               AND (username LIKE CONCAT('%', #{keyword}, '%')
                    OR ip LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="success != null">
               AND success = #{success}
            </if>
            </script>
            """)
    long count(@Param("tenantId") Long tenantId,
               @Param("keyword") String keyword,
               @Param("success") Integer success);
}