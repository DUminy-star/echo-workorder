package com.echo.workorder.mapper;

import com.echo.workorder.entity.TicketEvent;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TicketEventMapper {
    @Insert("INSERT INTO ticket_event(ticket_id, actor_id, event_type, content, created_at) " +
            "VALUES(#{ticketId}, #{actorId}, #{eventType}, #{content}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TicketEvent event);

    @Select("SELECT e.id, e.ticket_id, e.actor_id, e.event_type, e.content, e.created_at, " +
            "u.display_name AS actor_name, u.role AS actor_role " +
            "FROM ticket_event e LEFT JOIN sys_user u ON u.id = e.actor_id " +
            "WHERE e.ticket_id = #{ticketId} ORDER BY e.created_at ASC, e.id ASC")
    List<TicketEvent> listByTicketId(@Param("ticketId") Long ticketId);
}
