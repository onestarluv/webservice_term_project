package org.gomsv.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostCreateRequest(
        @NotBlank(message = "제목을 입력하세요.")
        @Size(max = 100, message = "제목은 100자까지 입력할 수 있습니다.")
        String title,
        @NotBlank(message = "본문을 입력하세요.")
        @Size(max = 3000, message = "본문은 3000자까지 입력할 수 있습니다.")
        String content) {
}
