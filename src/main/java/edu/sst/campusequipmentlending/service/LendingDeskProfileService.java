package edu.sst.campusequipmentlending.service;

import edu.sst.campusequipmentlending.dto.LendingDeskProfileCreateRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfilePageResponse;
import edu.sst.campusequipmentlending.dto.LendingDeskProfilePatchRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileReplaceRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileResponse;
import edu.sst.campusequipmentlending.entity.LendingDeskProfile;
import edu.sst.campusequipmentlending.exception.DuplicateLendingDeskProfileEmailException;
import edu.sst.campusequipmentlending.exception.InvalidRequestException;
import edu.sst.campusequipmentlending.exception.LendingDeskProfileNotFoundException;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LendingDeskProfileService {

    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MIN_DESCRIPTION_LENGTH = 5;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_TAG_COUNT = 10;
    private static final int MIN_TAG_LENGTH = 1;
    private static final int MAX_TAG_LENGTH = 40;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final LendingDeskProfileRepository profileRepository;

    public LendingDeskProfileService(LendingDeskProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    @Transactional
    public LendingDeskProfileResponse create(LendingDeskProfileCreateRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String name = validateText(request.name(), "name", MIN_NAME_LENGTH, MAX_NAME_LENGTH, errors);
        String email = validateEmail(request.email(), errors);
        String description = validateText(request.description(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH, errors);
        Set<String> tags = validateTags(request.tags(), errors);
        throwIfInvalid(errors);

        ensureEmailUnique(email, null);

        LendingDeskProfile profile = new LendingDeskProfile(name, email, description, tags);
        LendingDeskProfile saved = saveProfile(profile, email);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public LendingDeskProfilePageResponse findAll(int page, int size) {
        Pageable pageable = buildPageable(page, size);
        return toPageResponse(profileRepository.findAll(pageable));
    }

    @Transactional(readOnly = true)
    public LendingDeskProfileResponse findById(Long id) {
        validatePositiveId(id, "id");
        return toResponse(getProfileOrThrow(id));
    }

    @Transactional
    public LendingDeskProfileResponse replace(Long id, LendingDeskProfileReplaceRequest request) {
        validatePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String name = validateText(request.name(), "name", MIN_NAME_LENGTH, MAX_NAME_LENGTH, errors);
        String email = validateEmail(request.email(), errors);
        String description = validateText(request.description(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH, errors);
        Set<String> tags = validateTags(request.tags(), errors);
        throwIfInvalid(errors);

        LendingDeskProfile existing = getProfileOrThrow(id);
        ensureEmailUnique(email, existing.getId());

        existing.setName(name);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        LendingDeskProfile saved = saveProfile(existing, email);
        return toResponse(saved);
    }

    @Transactional
    public LendingDeskProfileResponse patch(Long id, LendingDeskProfilePatchRequest request) {
        validatePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        boolean anyProvided = request.isNameProvided()
                || request.isEmailProvided()
                || request.isDescriptionProvided()
                || request.isTagsProvided();
        if (!anyProvided) {
            return toResponse(getProfileOrThrow(id));
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String nextName = null;
        String nextEmail = null;
        String nextDescription = null;
        Set<String> nextTags = null;

        if (request.isNameProvided()) {
            nextName = validateText(request.getName(), "name", MIN_NAME_LENGTH, MAX_NAME_LENGTH, errors);
        }
        if (request.isEmailProvided()) {
            nextEmail = validateEmail(request.getEmail(), errors);
        }
        if (request.isDescriptionProvided()) {
            nextDescription = validateText(request.getDescription(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH, errors);
        }
        if (request.isTagsProvided()) {
            nextTags = validateTags(request.getTags(), errors);
        }
        throwIfInvalid(errors);

        LendingDeskProfile existing = getProfileOrThrow(id);

        if (request.isNameProvided()) {
            existing.setName(nextName);
        }
        if (request.isEmailProvided()) {
            ensureEmailUnique(nextEmail, existing.getId());
            existing.setEmail(nextEmail);
        }
        if (request.isDescriptionProvided()) {
            existing.setDescription(nextDescription);
        }
        if (request.isTagsProvided()) {
            existing.setTags(nextTags);
        }

        LendingDeskProfile saved = saveProfile(existing, existing.getEmail());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public LendingDeskProfilePageResponse searchByTag(String tag, int page, int size) {
        Map<String, String> errors = new LinkedHashMap<>();
        String trimmedTag = validateText(tag, "tag", MIN_TAG_LENGTH, MAX_TAG_LENGTH, errors);
        validatePagingInto(page, size, errors);
        throwIfInvalid(errors);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
        return toPageResponse(profileRepository.findDistinctByTag(trimmedTag, pageable));
    }

    private LendingDeskProfile getProfileOrThrow(Long id) {
        return profileRepository.findById(id)
                .orElseThrow(() -> new LendingDeskProfileNotFoundException(id));
    }

    private void ensureEmailUnique(String email, Long currentId) {
        Optional<LendingDeskProfile> existingWithEmail = profileRepository.findByEmailIgnoreCase(email);
        if (existingWithEmail.isPresent()) {
            Long existingId = existingWithEmail.get().getId();
            if (currentId == null || !currentId.equals(existingId)) {
                throw new DuplicateLendingDeskProfileEmailException(
                        "Contact email already exists: " + email
                );
            }
        }
    }

    private LendingDeskProfile saveProfile(LendingDeskProfile profile, String email) {
        try {
            return profileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateLendingDeskProfileEmailException(
                    "Contact email already exists: " + email
            );
        }
    }

    private Pageable buildPageable(int page, int size) {
        Map<String, String> errors = new LinkedHashMap<>();
        validatePagingInto(page, size, errors);
        throwIfInvalid(errors);
        return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
    }

    private void validatePagingInto(int page, int size, Map<String, String> errors) {
        if (page < 0) {
            errors.putIfAbsent("page", "must be greater than or equal to 0");
        }
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            errors.putIfAbsent("size", "must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        }
    }

    private void validatePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException(
                    "Validation failed",
                    Map.of(fieldName, fieldName + " must be a positive integer")
            );
        }
    }

    private String validateText(
            String value,
            String fieldName,
            int minLength,
            int maxLength,
            Map<String, String> errors
    ) {
        if (value == null || value.isBlank()) {
            errors.putIfAbsent(fieldName, fieldName + " must not be null or blank");
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() < minLength || trimmed.length() > maxLength) {
            errors.putIfAbsent(
                    fieldName,
                    fieldName + " must be between " + minLength + " and " + maxLength + " characters"
            );
            return null;
        }
        return trimmed;
    }

    private String validateEmail(String value, Map<String, String> errors) {
        if (value == null || value.isBlank()) {
            errors.putIfAbsent("email", "email must not be null or blank");
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_EMAIL_LENGTH) {
            errors.putIfAbsent("email", "email must be at most " + MAX_EMAIL_LENGTH + " characters");
            return null;
        }
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            errors.putIfAbsent("email", "email must be a valid email address");
            return null;
        }
        return trimmed;
    }

    private Set<String> validateTags(List<String> rawTags, Map<String, String> errors) {
        if (rawTags == null) {
            errors.putIfAbsent("tags", "tags must not be null");
            return null;
        }
        if (rawTags.size() > MAX_TAG_COUNT) {
            errors.putIfAbsent("tags", "tags must contain at most " + MAX_TAG_COUNT + " entries");
            return null;
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (int i = 0; i < rawTags.size(); i++) {
            String rawTag = rawTags.get(i);
            if (rawTag == null || rawTag.isBlank()) {
                errors.putIfAbsent("tags[" + i + "]", "tags must not contain blank values");
                continue;
            }
            String trimmed = rawTag.trim();
            if (trimmed.length() < MIN_TAG_LENGTH || trimmed.length() > MAX_TAG_LENGTH) {
                errors.putIfAbsent(
                        "tags[" + i + "]",
                        "each tag must be between " + MIN_TAG_LENGTH + " and " + MAX_TAG_LENGTH + " characters"
                );
                continue;
            }
            normalized.add(trimmed);
        }
        return normalized;
    }

    private void throwIfInvalid(Map<String, String> errors) {
        if (!errors.isEmpty()) {
            throw new InvalidRequestException("Validation failed", errors);
        }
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

    private LendingDeskProfilePageResponse toPageResponse(Page<LendingDeskProfile> pageResult) {
        List<LendingDeskProfileResponse> content = pageResult.getContent().stream()
                .map(this::toResponse)
                .toList();
        boolean noMatches = pageResult.getTotalElements() == 0;
        boolean first = noMatches || pageResult.isFirst();
        boolean last = noMatches || pageResult.isLast();
        return new LendingDeskProfilePageResponse(
                content,
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.getTotalPages(),
                first,
                last
        );
    }
}
