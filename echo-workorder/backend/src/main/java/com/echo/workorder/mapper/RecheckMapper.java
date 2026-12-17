package com.echo.workorder.mapper;

import com.echo.workorder.entity.TicketRecheck;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RecheckMapper {
    /** 幂等为所有已闭环工单补齐复诊计划；NEW 的开始时间用真实 closed_at + 24 小时。 */
    @Insert("INSERT IGNORE INTO ticket_recheck(ticket_id, reporter_id, due_at, status, created_at) " +
            "SELECT t.id, t.reporter_id, DATE_ADD(COALESCE(t.closed_at, t.updated_at), INTERVAL 24 HOUR), 'PENDING', NOW() " +
            "FROM ticket t WHERE t.status = 'CLOSED'")
    int ensurePlans();

    @Select("SELECT rc.id, rc.ticket_id, rc.reporter_id, rc.due_at, rc.status, rc.note, rc.created_at, rc.responded_at, " +
            "rc.followup_ticket_id, t.ticket_no, t.title, t.urgency, t.satisfaction, t.feedback, " +
            "c.name AS category_name, COALESCE(l.full_name, t.location_text) AS location_name, " +
            "a.display_name AS assignee_name, r.display_name AS reporter_name, f.ticket_no AS followup_ticket_no, f.status AS followup_ticket_status, " +
            "CASE WHEN rc.status = 'PENDING' AND rc.due_at < NOW() THEN 1 ELSE 0 END AS overdue " +
            "FROM ticket_recheck rc JOIN ticket t ON t.id = rc.ticket_id " +
            "LEFT JOIN fault_category c ON c.id = t.category_id LEFT JOIN campus_location l ON l.id = t.location_id " +
            "LEFT JOIN sys_user a ON a.id = t.assignee_id LEFT JOIN sys_user r ON r.id = rc.reporter_id " +
            "LEFT JOIN ticket f ON f.id = rc.followup_ticket_id ")
    List<TicketRecheck> queryAll();

    @Select("SELECT rc.id, rc.ticket_id, rc.reporter_id, rc.due_at, rc.status, rc.note, rc.created_at, rc.responded_at, " +
            "rc.followup_ticket_id, t.ticket_no, t.title, t.urgency, t.satisfaction, t.feedback, " +
            "c.name AS category_name, COALESCE(l.full_name, t.location_text) AS location_name, " +
            "a.display_name AS assignee_name, r.display_name AS reporter_name, f.ticket_no AS followup_ticket_no, f.status AS followup_ticket_status, " +
            "CASE WHEN rc.status = 'PENDING' AND rc.due_at < NOW() THEN 1 ELSE 0 END AS overdue " +
            "FROM ticket_recheck rc JOIN ticket t ON t.id = rc.ticket_id " +
            "LEFT JOIN fault_category c ON c.id = t.category_id LEFT JOIN campus_location l ON l.id = t.location_id " +
            "LEFT JOIN sys_user a ON a.id = t.assignee_id LEFT JOIN sys_user r ON r.id = rc.reporter_id " +
            "LEFT JOIN ticket f ON f.id = rc.followup_ticket_id WHERE rc.reporter_id = #{reporterId} " +
            "ORDER BY FIELD(rc.status,'PENDING','RECURRED','RECOVERED'), rc.due_at ASC, rc.id DESC")
    List<TicketRecheck> findByReporter(@Param("reporterId") Long reporterId);

    @Select("SELECT rc.id, rc.ticket_id, rc.reporter_id, rc.due_at, rc.status, rc.note, rc.created_at, rc.responded_at, " +
            "rc.followup_ticket_id, t.ticket_no, t.title, t.urgency, t.satisfaction, t.feedback, " +
            "c.name AS category_name, COALESCE(l.full_name, t.location_text) AS location_name, " +
            "a.display_name AS assignee_name, r.display_name AS reporter_name, f.ticket_no AS followup_ticket_no, f.status AS followup_ticket_status, " +
            "CASE WHEN rc.status = 'PENDING' AND rc.due_at < NOW() THEN 1 ELSE 0 END AS overdue " +
            "FROM ticket_recheck rc JOIN ticket t ON t.id = rc.ticket_id " +
            "LEFT JOIN fault_category c ON c.id = t.category_id LEFT JOIN campus_location l ON l.id = t.location_id " +
            "LEFT JOIN sys_user a ON a.id = t.assignee_id LEFT JOIN sys_user r ON r.id = rc.reporter_id " +
            "LEFT JOIN ticket f ON f.id = rc.followup_ticket_id WHERE rc.ticket_id = #{ticketId}")
    TicketRecheck findByTicketId(@Param("ticketId") Long ticketId);

    /** 只有待复诊可被本人回应一次，状态条件更新防止双击产生两张返修票。 */
    @Update("UPDATE ticket_recheck SET status = #{status}, note = #{note}, responded_at = #{now}, " +
            "followup_ticket_id = #{followupTicketId} WHERE ticket_id = #{ticketId} AND reporter_id = #{reporterId} AND status = 'PENDING'")
    int respond(@Param("ticketId") Long ticketId, @Param("reporterId") Long reporterId, @Param("status") String status,
                @Param("note") String note, @Param("now") LocalDateTime now, @Param("followupTicketId") Long followupTicketId);
}
