package edu.sst.campusequipmentlending.service;

import edu.sst.campusequipmentlending.dto.LendingDeskProfileCreateRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfilePatchRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileReplaceRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileResponse;
import edu.sst.campusequipmentlending.entity.LendingDeskProfile;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LendingDeskProfileService {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_EMAIL_LENGTH = 255;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_TAG_LENGTH = 100;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final LendingDeskProfileRepository profileRepository;

    public LendingDeskProfileService(LendingDeskProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional
    public LendingDeskProfileResponse create(LendingDeskProfileCreateRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        String name = normalizeRequiredText(request.name(), "name", MAX_NAME_LENGTH);
        String email = normalizeRequiredEmail(request.email());
        String description = normalizeRequiredText(request.description(), "description", MAX_DESCRIPTION_LENGTH);
        Set<String> tags = normalizeRequiredTags(request.tags());

        ensureEmailUnique(email, null);

        LendingDeskProfile profile = new LendingDeskProfile(name, email, description, tags);
        LendingDeskProfile saved = profileRepository.save(profile);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LendingDeskProfileResponse> findAll() {
        return profileRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LendingDeskProfileResponse findById(Long id) {
        return toResponse(getProfileOrThrow(id));
    }

    @Transactional
    public LendingDeskProfileResponse replace(Long id, LendingDeskProfileReplaceRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        LendingDeskProfile existing = getProfileOrThrow(id);

        String name = normalizeRequiredText(request.name(), "name", MAX_NAME_LENGTH);
        String email = normalizeRequiredEmail(request.email());
        String description = normalizeRequiredText(request.description(), "description", MAX_DESCRIPTION_LENGTH);
        Set<String> tags = normalizeRequiredTags(request.tags());

        ensureEmailUnique(email, existing.getId());

        existing.setName(name);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        LendingDeskProfile saved = profileRepository.save(existing);
        return toResponse(saved);
    }

    @Transactional
    public LendingDeskProfileResponse patch(Long id, LendingDeskProfilePatchRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        LendingDeskProfile existing = getProfileOrThrow(id);

        if (request.isNameProvided()) {
            existing.setName(normalizeRequiredText(request.getName(), "name", MAX_NAME_LENGTH));
        }

        if (request.isEmailProvided()) {
            String email = normalizeRequiredEmail(request.getEmail());
            ensureEmailUnique(email, existing.getId());
            existing.setEmail(email);
        }

        if (request.isDescriptionProvided()) {
            existing.setDescription(normalizeRequiredText(request.getDescription(), "description", MAX_DESCRIPTION_LENGTH));
        }

        if (request.isTagsProvided()) {
            existing.setTags(normalizeRequiredTags(request.getTags()));
        }

        LendingDeskProfile saved = profileRepository.save(existing);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LendingDeskProfileResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tag query parameter must not be blank");
        }
        String trimmedTag = tag.trim();
        return profileRepository.findDistinctByTag(trimmedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    private LendingDeskProfile getProfileOrThrow(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Profile id must not be null");
        }
        return profileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Lending desk profile not found with id: " + id
                ));
    }

    private void ensureEmailUnique(String email, Long currentId) {
        Optional<LendingDeskProfile> existingWithEmail = profileRepository.findByEmailIgnoreCase(email);
        if (existingWithEmail.isPresent()) {
            Long existingId = existingWithEmail.get().getId();
            if (currentId == null || !currentId.equals(existingId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Contact email already exists: " + email
                );
            }
        }
    }

    private String normalizeRequiredText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must not be null or blank"
            );
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must be at most " + maxLength + " characters"
            );
        }
        return trimmed;
    }

    private String normalizeRequiredEmail(String value) {
        String trimmed = normalizeRequiredText(value, "email", MAX_EMAIL_LENGTH);
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "email must be a valid email address"
            );
        }
        return trimmed;
    }

    private Set<String> normalizeRequiredTags(List<String> rawTags) {
        if (rawTags == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tags must not be null");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String tag : rawTags) {
            normalized.add(normalizeRequiredText(tag, "tag", MAX_TAG_LENGTH));
        }
        return normalized;
    }

    private LendingDeskProfileResponse toResponse(LendingDeskProfile profile) {
        return new LendingDeskProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getDescription(),
                new ArrayList<>(profile.getTags())
        );
    }
}
