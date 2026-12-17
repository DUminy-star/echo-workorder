package com.echo.workorder.mapper;

import com.echo.workorder.entity.FaultCategory;
import com.echo.workorder.entity.Location;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ReferenceMapper {
    @Select("SELECT * FROM campus_location WHERE active = 1 ORDER BY id")
    List<Location> listLocations();

    @Select("SELECT * FROM fault_category WHERE active = 1 ORDER BY id")
    List<FaultCategory> listCategories();

    @Select("SELECT * FROM campus_location WHERE id = #{id}")
    Location findLocation(@org.apache.ibatis.annotations.Param("id") Long id);

    @Select("SELECT * FROM fault_category WHERE id = #{id}")
    FaultCategory findCategory(@org.apache.ibatis.annotations.Param("id") Long id);

    @Select("SELECT * FROM fault_category WHERE code = #{code} LIMIT 1")
    FaultCategory findCategoryByCode(@org.apache.ibatis.annotations.Param("code") String code);
}
