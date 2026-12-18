package com.echo.workorder.service;

import com.echo.workorder.common.BusinessException;
import com.echo.workorder.common.Roles;
import com.echo.workorder.dto.EchoBoardTicketView;
import com.echo.workorder.dto.EchoBoardView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.ResonanceMapper;
import com.echo.workorder.mapper.TicketMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * v1.3 回声广场：把“我也遇到了”的入口带到报修人的一级导航。
 * 只返回仍在办工单的公开摘要与当前用户自己的共鸣状态，不泄露报修人姓名、电话；
 * 是否共鸣仍由报修人自行判断，后端 resonate 事务负责真实约束。
 */
@Service
@RequiredArgsConstructor
public class EchoBoardService {
    private final TicketMapper ticketMapper;
    private final ResonanceMapper resonanceMapper;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public EchoBoardView board(User viewer) {
        if (!Roles.REPORTER.equals(viewer.getRole())) {
            throw BusinessException.forbidden("回声广场面向报修人开放");
        }
        List<Ticket> rows = ticketMapper.findOpenForEchoBoard();
        List<EchoBoardTicketView> tickets = new ArrayList<>();
        long totalResonances = 0;
        long waitingForYou = 0;
        for (Ticket t : rows) {
            EchoBoardTicketView v = new EchoBoardTicketView();
            v.setId(t.getId());
            v.setTicketNo(t.getTicketNo());
            v.setTitle(t.getTitle());
            v.setDescription(t.getDescription());
            v.setStatus(t.getStatus());
            v.setUrgency(t.getUrgency());
            v.setCategoryName(t.getCategoryName());
            v.setCategoryCode(t.getCategoryCode());
            v.setLocationName(t.getLocationName());
            v.setCreatedAt(t.getCreatedAt());
            v.setEchoCount(t.getEchoCount() == null ? 0 : t.getEchoCount());
            int rc = t.getResonanceCount() == null ? 0 : t.getResonanceCount();
            v.setResonanceCount(rc);
            boolean mine = viewer.getId().equals(t.getReporterId());
            boolean resonated = resonanceMapper.countByTicketAndReporter(t.getId(), viewer.getId()) > 0;
            v.setMine(mine);
            v.setResonated(resonated);
            v.setCanResonate(!mine && !resonated);
            totalResonances += rc;
            if (v.isCanResonate()) waitingForYou++;
            tickets.add(v);
        }
        EchoBoardView board = new EchoBoardView();
        board.setGeneratedAt(LocalDateTime.now(ZONE).format(TIME_FMT));
        board.setTickets(tickets);
        board.setOpenCount(tickets.size());
        board.setTotalResonances(totalResonances);
        board.setWaitingForYou(waitingForYou);
        return board;
    }
}
