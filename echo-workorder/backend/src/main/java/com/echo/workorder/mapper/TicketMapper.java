package com.echo.workorder.mapper;

import com.echo.workorder.entity.Ticket;
import com.echo.workorder.dto.SimilarCaseView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface TicketMapper {
    int insert(Ticket ticket);

    int updateTicketNo(@Param("id") Long id, @Param("ticketNo") String ticketNo);

    Ticket findById(@Param("id") Long id);

    List<Ticket> search(@Param("status") String status, @Param("urgency") String urgency,
                        @Param("categoryId") Long categoryId, @Param("keyword") String keyword,
                        @Param("userId") Long userId, @Param("role") String role,
                        @Param("offset") int offset, @Param("size") int size);

    long count(@Param("status") String status, @Param("urgency") String urgency,
               @Param("categoryId") Long categoryId, @Param("keyword") String keyword,
               @Param("userId") Long userId, @Param("role") String role);

    int assign(@Param("id") Long id, @Param("assigneeId") Long assigneeId, @Param("now") LocalDateTime now);

    int resolve(@Param("id") Long id, @Param("now") LocalDateTime now);

    int accept(@Param("id") Long id, @Param("rating") Integer rating, @Param("feedback") String feedback,
               @Param("now") LocalDateTime now);

    int reopen(@Param("id") Long id, @Param("now") LocalDateTime now);

    int touch(@Param("id") Long id, @Param("now") LocalDateTime now);

    List<Ticket> findSimilar(@Param("categoryId") Long categoryId, @Param("locationId") Long locationId);

    /** v1.3 回声广场：全部仍在办工单的公开摘要，按共鸣热度、紧急度排序。 */
    List<Ticket> findOpenForEchoBoard();

    long countActiveByAssignee(@Param("assigneeId") Long assigneeId);

    long countUrgentActiveByAssignee(@Param("assigneeId") Long assigneeId);

    /** 比当前工单更早创建、同地点同类别且仍在处理链路中的重复候选。 */
    List<Ticket> findMergeCandidates(@Param("ticketId") Long ticketId, @Param("categoryId") Long categoryId,
                                     @Param("locationId") Long locationId, @Param("createdAt") LocalDateTime createdAt);

    /** 主工单下已并入的回声票。 */
    List<Ticket> findMergedChildren(@Param("parentId") Long parentId);

    long countMergedChildren(@Param("parentId") Long parentId);

    long countMergedChildrenForReporter(@Param("parentId") Long parentId, @Param("reporterId") Long reporterId);

    int markMerged(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId,
                   @Param("now") LocalDateTime now);

    int absorbEcho(@Param("targetId") Long targetId, @Param("urgency") String urgency,
                   @Param("safetyFlag") boolean safetyFlag, @Param("now") LocalDateTime now);

    /** 同故障类别已闭环的真实案例，用于现场维修经验复用。 */
    List<SimilarCaseView> findSimilarCases(@Param("ticketId") Long ticketId, @Param("categoryId") Long categoryId,
                                           @Param("locationId") Long locationId);

    /** 值班交接需持续关注的高危／紧急未闭环工单。 */
    List<Ticket> findPriorityWatch(@Param("limit") int limit);
}
