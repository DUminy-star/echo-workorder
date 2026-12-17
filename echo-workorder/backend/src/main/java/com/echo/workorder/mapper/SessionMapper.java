package com.echo.workorder.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface SessionMapper {
    @Insert("INSERT INTO auth_session(token, user_id, expires_at, created_at) VALUES(#{token}, #{userId}, #{expiresAt}, #{createdAt})")
    int insert(@Param("token") String token, @Param("userId") Long userId,
               @Param("expiresAt") LocalDateTime expiresAt, @Param("createdAt") LocalDateTime createdAt);

    @Select("SELECT user_id FROM auth_session WHERE token = #{token} AND expires_at > NOW()")
    Long findUserId(@Param("token") String token);

    @Delete("DELETE FROM auth_session WHERE token = #{token}")
    int delete(@Param("token") String token);

    @Delete("DELETE FROM auth_session WHERE expires_at <= NOW()")
    int purgeExpired();
}
