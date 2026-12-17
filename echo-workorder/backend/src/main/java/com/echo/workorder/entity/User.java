package com.echo.workorder.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Data
public class User {
    private Long id;
    private String username;
    @JsonIgnore
    private String passwordHash;
    private String displayName;
    private String phone;
    private String role;
    private String title;
    private String skillTags;
    private Boolean active;
    private LocalDateTime createdAt;

    public List<String> getSkillList() {
        if (skillTags == null || skillTags.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(skillTags.split("[,，]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
