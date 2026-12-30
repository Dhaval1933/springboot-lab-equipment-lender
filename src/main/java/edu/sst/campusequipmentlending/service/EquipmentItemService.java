package edu.sst.campusequipmentlending.service;

import edu.sst.campusequipmentlending.dto.EquipmentItemCreateRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemPageResponse;
import edu.sst.campusequipmentlending.dto.EquipmentItemPatchRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemReplaceRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemResponse;
import edu.sst.campusequipmentlending.entity.EquipmentItem;
import edu.sst.campusequipmentlending.entity.LendingDeskProfile;
import edu.sst.campusequipmentlending.exception.EquipmentItemNotFoundException;
import edu.sst.campusequipmentlending.exception.InvalidRequestException;
import edu.sst.campusequipmentlending.exception.LendingDeskProfileNotFoundException;
import edu.sst.campusequipmentlending.repository.EquipmentItemRepository;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EquipmentItemService {

    private static final int MIN_NAME_LENGTH = 2;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MIN_DESCRIPTION_LENGTH = 5;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_TAG_COUNT = 10;
    private static final int MIN_TAG_LENGTH = 1;
    private static final int MAX_TAG_LENGTH = 40;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final EquipmentItemRepository equipmentItemRepository;
    private final LendingDeskProfileRepository profileRepository;

    public EquipmentItemService(
            EquipmentItemRepository equipmentItemRepository,
            LendingDeskProfileRepository profileRepository
    ) {
        this.equipmentItemRepository = equipmentItemRepository;
        this.profileRepository = profileRepository;
    }

    @Transactional
    public EquipmentItemResponse create(EquipmentItemCreateRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String name = validateText(request.name(), "name", MIN_NAME_LENGTH, MAX_NAME_LENGTH, errors);
        String description = validateText(request.description(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH, errors);
        Set<String> tags = validateTags(request.tags(), errors);
        validatePositiveIdInto(request.ownerId(), "ownerId", errors);
        throwIfInvalid(errors);

        LendingDeskProfile owner = getOwnerOrThrow(request.ownerId());
        EquipmentItem item = new EquipmentItem(name, description, tags, owner);
        EquipmentItem saved = equipmentItemRepository.saveAndFlush(item);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public EquipmentItemPageResponse findAll(int page, int size) {
        Pageable pageable = buildPageable(page, size);
        return toPageResponse(equipmentItemRepository.findAll(pageable));
    }

    @Transactional(readOnly = true)
    public EquipmentItemResponse findById(Long id) {
        validatePositiveId(id, "id");
        return toResponse(getItemOrThrow(id));
    }

    @Transactional
    public EquipmentItemResponse replace(Long id, EquipmentItemReplaceRequest request) {
        validatePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String name = validateText(request.name(), "name", MIN_NAME_LENGTH, MAX_NAME_LENGTH, errors);
        String description = validateText(request.description(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH, errors);
        Set<String> tags = validateTags(request.tags(), errors);
        validatePositiveIdInto(request.ownerId(), "ownerId", errors);
        throwIfInvalid(errors);

        EquipmentItem existing = getItemOrThrow(id);
        LendingDeskProfile owner = getOwnerOrThrow(request.ownerId());

        existing.setName(name);
        existing.setDescription(description);
        existing.setTags(tags);
        existing.setOwner(owner);

        EquipmentItem saved = equipmentItemRepository.saveAndFlush(existing);
        return toResponse(saved);
    }

    @Transactional
    public EquipmentItemResponse patch(Long id, EquipmentItemPatchRequest request) {
        validatePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body must not be null");
        }

        boolean anyProvided = request.isNameProvided()
                || request.isDescriptionProvided()
                || request.isTagsProvided()
                || request.isOwnerIdProvided();
        if (!anyProvided) {
            return toResponse(getItemOrThrow(id));
        }

        Map<String, String> errors = new LinkedHashMap<>();
        String nextName = null;
        String nextDescription = null;
        Set<String> nextTags = null;

        if (request.isNameProvided()) {
            nextName = validateText(request.getName(), "name", MIN_NAME_LENGTH, MAX_NAME_LENGTH, errors);
        }
        if (request.isDescriptionProvided()) {
            nextDescription = validateText(request.getDescription(), "description", MIN_DESCRIPTION_LENGTH, MAX_DESCRIPTION_LENGTH, errors);
        }
        if (request.isTagsProvided()) {
            nextTags = validateTags(request.getTags(), errors);
        }
        if (request.isOwnerIdProvided()) {
            validatePositiveIdInto(request.getOwnerId(), "ownerId", errors);
        }
        throwIfInvalid(errors);

        EquipmentItem existing = getItemOrThrow(id);

        if (request.isNameProvided()) {
            existing.setName(nextName);
        }
        if (request.isDescriptionProvided()) {
            existing.setDescription(nextDescription);
        }
        if (request.isTagsProvided()) {
            existing.setTags(nextTags);
        }
        if (request.isOwnerIdProvided()) {
            existing.setOwner(getOwnerOrThrow(request.getOwnerId()));
        }

        EquipmentItem saved = equipmentItemRepository.saveAndFlush(existing);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public EquipmentItemPageResponse searchByTag(String tag, int page, int size) {
        Map<String, String> errors = new LinkedHashMap<>();
        String trimmedTag = validateText(tag, "tag", MIN_TAG_LENGTH, MAX_TAG_LENGTH, errors);
        validatePagingInto(page, size, errors);
        throwIfInvalid(errors);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
        return toPageResponse(equipmentItemRepository.findDistinctByTag(trimmedTag, pageable));
    }

    @Transactional(readOnly = true)
    public EquipmentItemPageResponse findByOwnerId(Long ownerId, int page, int size) {
        Map<String, String> errors = new LinkedHashMap<>();
        validatePositiveIdInto(ownerId, "ownerId", errors);
        validatePagingInto(page, size, errors);
        throwIfInvalid(errors);

        if (!profileRepository.existsById(ownerId)) {
            throw new LendingDeskProfileNotFoundException(
                    "Owning lending desk profile not found with id: " + ownerId
            );
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
        return toPageResponse(equipmentItemRepository.findByOwner_Id(ownerId, pageable));
    }

    private EquipmentItem getItemOrThrow(Long id) {
        return equipmentItemRepository.findById(id)
                .orElseThrow(() -> new EquipmentItemNotFoundException(id));
    }

    private LendingDeskProfile getOwnerOrThrow(Long ownerId) {
        return profileRepository.findById(ownerId)
                .orElseThrow(() -> new LendingDeskProfileNotFoundException(
                        "Owning lending desk profile not found with id: " + ownerId
                ));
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
        Map<String, String> errors = new LinkedHashMap<>();
        validatePositiveIdInto(id, fieldName, errors);
        throwIfInvalid(errors);
    }

    private void validatePositiveIdInto(Long id, String fieldName, Map<String, String> errors) {
        if (id == null) {
            errors.putIfAbsent(fieldName, fieldName + " must not be null");
        } else if (id <= 0) {
            errors.putIfAbsent(fieldName, fieldName + " must be a positive integer");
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

    private EquipmentItemResponse toResponse(EquipmentItem item) {
        return new EquipmentItemResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                new ArrayList<>(item.getTags()),
                item.getOwner().getId()
        );
    }

    private EquipmentItemPageResponse toPageResponse(Page<EquipmentItem> pageResult) {
        List<EquipmentItemResponse> content = pageResult.getContent().stream()
                .map(this::toResponse)
                .toList();
        boolean noMatches = pageResult.getTotalElements() == 0;
        boolean first = noMatches || pageResult.isFirst();
        boolean last = noMatches || pageResult.isLast();
        return new EquipmentItemPageResponse(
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
