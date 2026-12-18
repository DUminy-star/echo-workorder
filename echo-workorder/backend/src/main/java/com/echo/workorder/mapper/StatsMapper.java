package com.echo.workorder.mapper;

import com.echo.workorder.dto.CategoryStat;
import com.echo.workorder.dto.DailyCount;
import com.echo.workorder.dto.OverviewStats;
import com.echo.workorder.dto.TechnicianLoad;
import com.echo.workorder.dto.HotspotView;
import com.echo.workorder.dto.EchoSiteView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface StatsMapper {
    OverviewStats selectOverview(@Param("userId") Long userId, @Param("role") String role);

    List<CategoryStat> selectCategoryStats(@Param("userId") Long userId, @Param("role") String role);

    List<DailyCount> selectCreatedByDay(@Param("since") String since, @Param("userId") Long userId, @Param("role") String role);

    List<DailyCount> selectClosedByDay(@Param("since") String since, @Param("userId") Long userId, @Param("role") String role);

    List<TechnicianLoad> selectTechnicianLoads();

    /** 近 24 小时同地点同类别的重复报告聚合，用于交接热点。 */
    List<HotspotView> selectHotspots();

    /** v1.2 回声星图：按地点汇总真实声量。 */
    List<EchoSiteView> selectEchoSites();
}
