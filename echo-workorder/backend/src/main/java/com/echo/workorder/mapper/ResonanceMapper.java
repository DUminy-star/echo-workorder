package com.echo.workorder.mapper;

import com.echo.workorder.entity.TicketResonance;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ResonanceMapper {
    @Insert("INSERT INTO ticket_resonance(ticket_id, reporter_id, note, voice_id, created_at) " +
            "VALUES(#{ticketId}, #{reporterId}, #{note}, #{voiceId}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TicketResonance resonance);

    @Select("SELECT r.*, u.display_name AS reporter_name, u.title AS reporter_title, " +
            "v.duration_ms AS voice_duration_ms, v.transcript AS voice_transcript " +
            "FROM ticket_resonance r JOIN sys_user u ON u.id = r.reporter_id " +
            "LEFT JOIN voice_record v ON v.id = r.voice_id " +
            "WHERE r.ticket_id = #{ticketId} ORDER BY r.created_at ASC, r.id ASC")
    List<TicketResonance> listByTicketId(@Param("ticketId") Long ticketId);

    @Select("SELECT COUNT(*) FROM ticket_resonance WHERE ticket_id = #{ticketId}")
    long countByTicketId(@Param("ticketId") Long ticketId);

    @Select("SELECT COUNT(*) FROM ticket_resonance WHERE ticket_id = #{ticketId} AND reporter_id = #{reporterId}")
    long countByTicketAndReporter(@Param("ticketId") Long ticketId, @Param("reporterId") Long reporterId);
}
