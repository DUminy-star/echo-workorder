package com.echo.workorder.controller;

import com.echo.workorder.common.ApiResponse;
import com.echo.workorder.entity.FaultCategory;
import com.echo.workorder.entity.Location;
import com.echo.workorder.mapper.ReferenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/meta")
@RequiredArgsConstructor
public class MetaController {
    private final ReferenceMapper referenceMapper;

    @GetMapping
    public ApiResponse<Map<String, Object>> meta() {
        Map<String, Object> data = new LinkedHashMap<>();
        List<Location> locations = referenceMapper.listLocations();
        List<FaultCategory> categories = referenceMapper.listCategories();
        data.put("locations", locations);
        data.put("categories", categories);
        data.put("serverDate", java.time.LocalDate.now().toString());
        return ApiResponse.ok(data);
    }
}
