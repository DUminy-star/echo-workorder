package com.echo.workorder.mapper;

import com.echo.workorder.entity.VoiceRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface VoiceRecordMapper {
    @Insert("INSERT INTO voice_record(ticket_id, uploader_id, kind, original_name, stored_name, mime_type, size_bytes, " +
            "duration_ms, transcript, status, created_at) VALUES(#{ticketId}, #{uploaderId}, #{kind}, #{originalName}, " +
            "#{storedName}, #{mimeType}, #{sizeBytes}, #{durationMs}, #{transcript}, #{status}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(VoiceRecord record);

    @Select("SELECT v.*, u.display_name AS uploader_name FROM voice_record v " +
            "LEFT JOIN sys_user u ON u.id = v.uploader_id WHERE v.id = #{id}")
    VoiceRecord findById(@Param("id") Long id);

    @Select("SELECT v.*, u.display_name AS uploader_name FROM voice_record v " +
            "LEFT JOIN sys_user u ON u.id = v.uploader_id WHERE v.ticket_id = #{ticketId} " +
            "ORDER BY v.created_at ASC, v.id ASC")
    List<VoiceRecord> listByTicketId(@Param("ticketId") Long ticketId);

    @Update("UPDATE voice_record SET ticket_id = #{ticketId}, kind = #{kind} " +
            "WHERE id = #{id} AND uploader_id = #{uploaderId} AND ticket_id IS NULL")
    int attachToTicket(@Param("id") Long id, @Param("ticketId") Long ticketId,
                       @Param("uploaderId") Long uploaderId, @Param("kind") String kind);

    /** 并单时把回声票的报修原声迁移到主工单，保证证据链不断。 */
    @Update("UPDATE voice_record SET ticket_id = #{targetId} WHERE ticket_id = #{sourceId}")
    int reassignTicket(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);
}
