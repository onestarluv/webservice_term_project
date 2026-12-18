package org.gomsv.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.gomsv.domain.Post.Category;

public record PostRequest(
        @NotBlank(message = "제목을 입력하세요.")
        @Size(max = 100, message = "제목은 100자까지 입력할 수 있습니다.")
        String title,
        @NotBlank(message = "본문을 입력하세요.")
        @Size(max = 3000, message = "본문은 3000자까지 입력할 수 있습니다.")
        String content,
        Category category,
        LocalDateTime startsAt,
        @Size(max = 100, message = "장소는 100자까지 입력할 수 있습니다.")
        String venue) {
    public PostRequest {
        title = title == null ? null : title.strip();
        content = content == null ? null : content.strip();
        venue = venue == null || venue.isBlank() ? null : venue.strip();
    }
}
