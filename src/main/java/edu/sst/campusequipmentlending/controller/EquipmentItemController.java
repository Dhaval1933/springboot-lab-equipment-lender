package edu.sst.campusequipmentlending.controller;

import edu.sst.campusequipmentlending.dto.EquipmentItemCreateRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemPageResponse;
import edu.sst.campusequipmentlending.dto.EquipmentItemPatchRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemReplaceRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemResponse;
import edu.sst.campusequipmentlending.service.EquipmentItemService;
import edu.sst.campusequipmentlending.validation.TrimmedSize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/listings")
@Validated
public class EquipmentItemController {

    private final EquipmentItemService equipmentItemService;

    public EquipmentItemController(EquipmentItemService equipmentItemService) {
        this.equipmentItemService = equipmentItemService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EquipmentItemResponse create(@Valid @RequestBody EquipmentItemCreateRequest request) {
        return equipmentItemService.create(request);
    }

    @GetMapping
    public EquipmentItemPageResponse findAll(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "page must be greater than or equal to 0") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "size must be between 1 and 100") @Max(value = 100, message = "size must be between 1 and 100") int size
    ) {
        return equipmentItemService.findAll(page, size);
    }

    @GetMapping("/{id}")
    public EquipmentItemResponse findById(
            @PathVariable @Positive(message = "id must be a positive integer") Long id
    ) {
        return equipmentItemService.findById(id);
    }

    @PutMapping("/{id}")
    public EquipmentItemResponse replace(
            @PathVariable @Positive(message = "id must be a positive integer") Long id,
            @Valid @RequestBody EquipmentItemReplaceRequest request
    ) {
        return equipmentItemService.replace(id, request);
    }

    @PatchMapping("/{id}")
    public EquipmentItemResponse patch(
            @PathVariable @Positive(message = "id must be a positive integer") Long id,
            @Valid @RequestBody EquipmentItemPatchRequest request
    ) {
        return equipmentItemService.patch(id, request);
    }

    @GetMapping("/search")
    public EquipmentItemPageResponse searchByTag(
            @RequestParam @NotBlank(message = "tag must not be blank") @TrimmedSize(min = 1, max = 40, message = "tag must be between 1 and 40 characters after trimming") String tag,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "page must be greater than or equal to 0") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "size must be between 1 and 100") @Max(value = 100, message = "size must be between 1 and 100") int size
    ) {
        return equipmentItemService.searchByTag(tag, page, size);
    }

    @GetMapping("/by-owner/{ownerId}")
    public EquipmentItemPageResponse findByOwnerId(
            @PathVariable @Positive(message = "ownerId must be a positive integer") Long ownerId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "page must be greater than or equal to 0") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "size must be between 1 and 100") @Max(value = 100, message = "size must be between 1 and 100") int size
    ) {
        return equipmentItemService.findByOwnerId(ownerId, page, size);
    }
}
