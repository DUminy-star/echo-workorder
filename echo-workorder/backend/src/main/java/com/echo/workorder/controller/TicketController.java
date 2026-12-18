package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.PageResult;
import com.echo.workorder.common.Roles;
import com.echo.workorder.common.TicketStatus;
import com.echo.workorder.common.UserContext;
import com.echo.workorder.dto.AcceptRequest;
import com.echo.workorder.dto.AssignRequest;
import com.echo.workorder.dto.AssignSuggestionView;
import com.echo.workorder.dto.CommentRequest;
import com.echo.workorder.dto.CreateTicketRequest;
import com.echo.workorder.dto.MergeRequest;
import com.echo.workorder.dto.ProgressRequest;
import com.echo.workorder.dto.ReopenRequest;
import com.echo.workorder.dto.ResolveRequest;
import com.echo.workorder.dto.ResonateRequest;
import com.echo.workorder.dto.SimilarCaseView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.service.SuggestionService;
import com.echo.workorder.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {
    private final TicketService ticketService;
    private final SuggestionService suggestionService;

    @GetMapping
    public ApiResponse<PageResult<Ticket>> list(@RequestParam(required = false) String status,
                                                @RequestParam(required = false) String urgency,
                                                @RequestParam(required = false) Long categoryId,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(ticketService.list(UserContext.get(), status, urgency, categoryId, keyword, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<Ticket> detail(@PathVariable Long id) {
        return ApiResponse.ok(ticketService.detail(id, UserContext.get()));
    }

    @PostMapping
    public ApiResponse<Ticket> create(@Valid @RequestBody CreateTicketRequest request) {
        return ApiResponse.ok("工单已提交，正在等待调度", ticketService.create(request, UserContext.get()));
    }

    @PostMapping("/{id}/assign")
    public ApiResponse<Ticket> assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return ApiResponse.ok("派单成功", ticketService.assign(id, request, UserContext.get()));
    }

    @GetMapping("/{id}/suggestions")
    public ApiResponse<List<AssignSuggestionView>> suggestions(@PathVariable Long id) {
        if (!Roles.DISPATCHER.equals(UserContext.get().getRole())) {
            throw BusinessException.forbidden("只有调度员可以查看派单建议");
        }
        Ticket ticket = ticketService.requireTicket(id);
        if (!TicketStatus.PENDING_DISPATCH.equals(ticket.getStatus())
                && !TicketStatus.PROCESSING.equals(ticket.getStatus())) {
            throw BusinessException.conflict("该工单当前不需要派单建议");
        }
        return ApiResponse.ok(suggestionService.suggest(ticket));
    }

    /** v1.1 回声聚合：查看可并入的较早同地点同类别主工单。 */
    @GetMapping("/{id}/merge-candidates")
    public ApiResponse<List<Ticket>> mergeCandidates(@PathVariable Long id) {
        return ApiResponse.ok(ticketService.mergeCandidates(id, UserContext.get()));
    }

    /** v1.1 回声聚合：把当前重复报修并入更早的主工单。 */
    @PostMapping("/{id}/merge")
    public ApiResponse<Ticket> merge(@PathVariable Long id, @Valid @RequestBody MergeRequest request) {
        return ApiResponse.ok("并单成功，重复报修已聚合到主工单", ticketService.merge(id, request.getTargetTicketId(), UserContext.get()));
    }

    /** v1.2 回声共鸣：把尚未提交的报修初稿化为既有主工单的一句补充和／或一段原声。 */
    @PostMapping("/{id}/resonate")
    public ApiResponse<Ticket> resonate(@PathVariable Long id, @Valid @RequestBody ResonateRequest request) {
        return ApiResponse.ok("你的声音已汇入主工单，无需再建重复工单", ticketService.resonate(id, request, UserContext.get()));
    }

    /** v1.1 历史回声：同类别已闭环工单的处置经验。 */
    @GetMapping("/{id}/similar-cases")
    public ApiResponse<List<SimilarCaseView>> similarCases(@PathVariable Long id) {
        return ApiResponse.ok(ticketService.similarCases(id, UserContext.get()));
    }

    @PostMapping("/{id}/progress")
    public ApiResponse<Ticket> progress(@PathVariable Long id, @Valid @RequestBody ProgressRequest request) {
        return ApiResponse.ok("处理进展已记录", ticketService.addProgress(id, request, UserContext.get()));
    }

    @PostMapping("/{id}/resolve")
    public ApiResponse<Ticket> resolve(@PathVariable Long id, @Valid @RequestBody ResolveRequest request) {
        return ApiResponse.ok("已提交完成，等待报修人验收", ticketService.resolve(id, request, UserContext.get()));
    }

    @PostMapping("/{id}/accept")
    public ApiResponse<Ticket> accept(@PathVariable Long id, @Valid @RequestBody AcceptRequest request) {
        return ApiResponse.ok("验收成功，感谢你的评价", ticketService.accept(id, request, UserContext.get()));
    }

    @PostMapping("/{id}/reopen")
    public ApiResponse<Ticket> reopen(@PathVariable Long id, @Valid @RequestBody ReopenRequest request) {
        return ApiResponse.ok("已申请返工，工单退回维修人员继续处理", ticketService.reopen(id, request, UserContext.get()));
    }

    @PostMapping("/{id}/comments")
    public ApiResponse<Ticket> comment(@PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return ApiResponse.ok("备注已添加", ticketService.comment(id, request.getContent(), UserContext.get()));
    }
}
