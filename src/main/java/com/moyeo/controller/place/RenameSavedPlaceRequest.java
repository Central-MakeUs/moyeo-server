package com.moyeo.controller.place;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.moyeo.domain.place.SavedPlaceCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "내 장소 별칭 및 카테고리 수정 요청")
public record RenameSavedPlaceRequest(
        @Schema(description = "새 장소 별칭", example = "새 회사", maxLength = 30)
        @NotBlank @Size(max = 30) String alias,

        @Schema(description = "새 장소 카테고리입니다. HOME은 집, WORK는 회사, OTHER는 직접 입력을 의미합니다. 생략하거나 null이면 기존 카테고리를 유지합니다.",
                allowableValues = {"HOME", "WORK", "OTHER"}, example = "WORK",
                nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        SavedPlaceCategory category
) {

    public RenameSavedPlaceRequest {
        alias = alias == null ? null : alias.strip();
    }

    @JsonCreator
    public static RenameSavedPlaceRequest fromJson(
            @JsonProperty("alias") String alias,
            @JsonProperty("category") String category
    ) {
        return new RenameSavedPlaceRequest(alias, category == null ? null : SavedPlaceCategory.valueOf(category));
    }
}
