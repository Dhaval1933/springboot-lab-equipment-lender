package edu.sst.campusequipmentlending.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public class LendingDeskProfilePatchRequest {

    @Size(min = 2, max = 100, message = "name must be between 2 and 100 characters")
    private String name;

    @Email(message = "email must be a valid email address")
    @Size(min = 1, max = 254, message = "email must not be blank and must be at most 254 characters")
    private String email;

    @Size(min = 5, max = 1000, message = "description must be between 5 and 1000 characters")
    private String description;

    @Size(max = 10, message = "tags must contain at most 10 entries")
    private List<@NotBlank(message = "tags must not contain blank values")
            @Size(min = 1, max = 40, message = "each tag must be between 1 and 40 characters") String> tags;

    private boolean nameProvided;
    private boolean emailProvided;
    private boolean descriptionProvided;
    private boolean tagsProvided;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.trim();
        this.nameProvided = true;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? null : email.trim();
        this.emailProvided = true;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? null : description.trim();
        this.descriptionProvided = true;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags == null ? null : tags.stream()
                .map(tag -> tag == null ? null : tag.trim())
                .toList();
        this.tagsProvided = true;
    }

    @JsonIgnore
    public boolean isNameProvided() {
        return nameProvided;
    }

    @JsonIgnore
    public boolean isEmailProvided() {
        return emailProvided;
    }

    @JsonIgnore
    public boolean isDescriptionProvided() {
        return descriptionProvided;
    }

    @JsonIgnore
    public boolean isTagsProvided() {
        return tagsProvided;
    }
}
