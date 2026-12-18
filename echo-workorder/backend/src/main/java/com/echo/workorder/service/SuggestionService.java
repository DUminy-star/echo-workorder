package com.echo.workorder.service;

import com.echo.workorder.common.Roles;
import com.echo.workorder.dto.AssignSuggestionView;
import com.echo.workorder.entity.Ticket;
import com.echo.workorder.entity.User;
import com.echo.workorder.mapper.TicketMapper;
import com.echo.workorder.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 可解释的派单建议：技能匹配 + 当前负载 + 高优先级积压，所有评分都是业务规则计算，不冒充机器学习预测。
 */
@Service
@RequiredArgsConstructor
public class SuggestionService {
    private final UserMapper userMapper;
    private final TicketMapper ticketMapper;

    public List<AssignSuggestionView> suggest(Ticket ticket) {
        List<AssignSuggestionView> result = new ArrayList<>();
        String requiredSkill = ticket.getCategoryRequiredSkill();
        for (User tech : userMapper.listTechnicians()) {
            List<String> skills = tech.getSkillList();
            boolean matches = requiredSkill != null && skills.contains(requiredSkill);
            int active = (int) ticketMapper.countActiveByAssignee(tech.getId());
            int urgent = (int) ticketMapper.countUrgentActiveByAssignee(tech.getId());
            int score = 40;
            List<String> reasons = new ArrayList<>();
            if (matches) {
                score += 50;
                reasons.add("技能匹配：" + requiredSkill);
            } else {
                reasons.add("技能标签未覆盖：" + (requiredSkill == null ? "综合维修" : requiredSkill));
            }
            if (active == 0) {
                score += 10;
                reasons.add("当前空闲，可立即响应");
            } else if (active == 1) {
                score += 4;
                reasons.add("当前有 1 单在办");
            } else {
                score -= Math.min(32, active * 8);
                reasons.add("当前有 " + active + " 单在办，负荷较高");
            }
            if (urgent > 0) {
                score -= urgent * 3;
                reasons.add("其中有 " + urgent + " 单为高危／紧急任务");
            }
            score = Math.max(0, Math.min(100, score));
            AssignSuggestionView view = new AssignSuggestionView();
            view.setTechnicianId(tech.getId());
            view.setDisplayName(tech.getDisplayName());
            view.setTitle(tech.getTitle());
            view.setSkills(skills);
            view.setActiveCount(active);
            view.setUrgentCount(urgent);
            view.setScore(score);
            view.setReasons(reasons);
            result.add(view);
        }
        result.sort(Comparator.comparingInt(AssignSuggestionView::getScore).reversed()
                .thenComparingInt(AssignSuggestionView::getActiveCount)
                .thenComparingLong(AssignSuggestionView::getTechnicianId));
        if (!result.isEmpty()) {
            result.get(0).setRecommended(true);
        }
        return result;
    }
}
