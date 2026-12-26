package edu.sst.campusequipmentlending.service;

import edu.sst.campusequipmentlending.dto.EquipmentItemCreateRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemPatchRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemReplaceRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemResponse;
import edu.sst.campusequipmentlending.entity.EquipmentItem;
import edu.sst.campusequipmentlending.entity.LendingDeskProfile;
import edu.sst.campusequipmentlending.repository.EquipmentItemRepository;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EquipmentItemService {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_TAG_LENGTH = 100;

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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        String name = normalizeRequiredText(request.name(), "name", MAX_NAME_LENGTH);
        String description = normalizeRequiredText(request.description(), "description", MAX_DESCRIPTION_LENGTH);
        Set<String> tags = normalizeRequiredTags(request.tags());
        LendingDeskProfile owner = getOwnerOrThrow(request.ownerId());

        EquipmentItem item = new EquipmentItem(name, description, tags, owner);
        EquipmentItem saved = equipmentItemRepository.save(item);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<EquipmentItemResponse> findAll() {
        return equipmentItemRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EquipmentItemResponse findById(Long id) {
        return toResponse(getItemOrThrow(id));
    }

    @Transactional
    public EquipmentItemResponse replace(Long id, EquipmentItemReplaceRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        EquipmentItem existing = getItemOrThrow(id);

        String name = normalizeRequiredText(request.name(), "name", MAX_NAME_LENGTH);
        String description = normalizeRequiredText(request.description(), "description", MAX_DESCRIPTION_LENGTH);
        Set<String> tags = normalizeRequiredTags(request.tags());
        LendingDeskProfile owner = getOwnerOrThrow(request.ownerId());

        existing.setName(name);
        existing.setDescription(description);
        existing.setTags(tags);
        existing.setOwner(owner);

        EquipmentItem saved = equipmentItemRepository.save(existing);
        return toResponse(saved);
    }

    @Transactional
    public EquipmentItemResponse patch(Long id, EquipmentItemPatchRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        EquipmentItem existing = getItemOrThrow(id);

        if (request.isNameProvided()) {
            existing.setName(normalizeRequiredText(request.getName(), "name", MAX_NAME_LENGTH));
        }

        if (request.isDescriptionProvided()) {
            existing.setDescription(normalizeRequiredText(request.getDescription(), "description", MAX_DESCRIPTION_LENGTH));
        }

        if (request.isTagsProvided()) {
            existing.setTags(normalizeRequiredTags(request.getTags()));
        }

        if (request.isOwnerIdProvided()) {
            existing.setOwner(getOwnerOrThrow(request.getOwnerId()));
        }

        EquipmentItem saved = equipmentItemRepository.save(existing);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<EquipmentItemResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tag query parameter must not be blank");
        }
        String trimmedTag = tag.trim();
        return equipmentItemRepository.findDistinctByTag(trimmedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EquipmentItemResponse> findByOwnerId(Long ownerId) {
        if (ownerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ownerId must not be null");
        }
        if (!profileRepository.existsById(ownerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Owning lending desk profile not found with id: " + ownerId
            );
        }
        return equipmentItemRepository.findByOwner_Id(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    private EquipmentItem getItemOrThrow(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Equipment item id must not be null");
        }
        return equipmentItemRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Equipment item not found with id: " + id
                ));
    }

    private LendingDeskProfile getOwnerOrThrow(Long ownerId) {
        if (ownerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ownerId must not be null");
        }
        return profileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Owning lending desk profile not found with id: " + ownerId
                ));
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

    private EquipmentItemResponse toResponse(EquipmentItem item) {
        return new EquipmentItemResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                new ArrayList<>(item.getTags()),
                item.getOwner().getId()
        );
    }
}
