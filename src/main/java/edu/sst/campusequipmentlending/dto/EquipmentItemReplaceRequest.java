package edu.sst.campusequipmentlending.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record EquipmentItemReplaceRequest(
        @NotBlank(message = "name must not be blank")
        @Size(max = 150, message = "name must be at most 150 characters")
        String name,

        @NotBlank(message = "description must not be blank")
        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        @NotNull(message = "tags must not be null")
        List<@NotBlank(message = "tags must not contain blank values")
                @Size(max = 100, message = "each tag must be at most 100 characters") String> tags,

        @NotNull(message = "ownerId must not be null")
        Long ownerId
) {
}
