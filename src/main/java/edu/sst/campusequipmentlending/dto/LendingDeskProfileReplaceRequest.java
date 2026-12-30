package edu.sst.campusequipmentlending.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record LendingDeskProfileReplaceRequest(
        @NotBlank(message = "name must not be blank")
        @Size(min = 2, max = 100, message = "name must be between 2 and 100 characters")
        String name,

        @NotBlank(message = "email must not be blank")
        @Email(message = "email must be a valid email address")
        @Size(max = 254, message = "email must be at most 254 characters")
        String email,

        @NotBlank(message = "description must not be blank")
        @Size(min = 5, max = 1000, message = "description must be between 5 and 1000 characters")
        String description,

        @NotNull(message = "tags must not be null")
        @Size(max = 10, message = "tags must contain at most 10 entries")
        List<@NotBlank(message = "tags must not contain blank values")
                @Size(min = 1, max = 40, message = "each tag must be between 1 and 40 characters") String> tags
) {
    public LendingDeskProfileReplaceRequest {
        name = name == null ? null : name.trim();
        email = email == null ? null : email.trim();
        description = description == null ? null : description.trim();
        tags = tags == null ? null : tags.stream()
                .map(tag -> tag == null ? null : tag.trim())
                .toList();
    }
}
