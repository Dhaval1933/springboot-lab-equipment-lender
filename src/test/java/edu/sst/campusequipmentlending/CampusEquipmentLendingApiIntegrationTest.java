package edu.sst.campusequipmentlending;

import edu.sst.campusequipmentlending.repository.EquipmentItemRepository;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CampusEquipmentLendingApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EquipmentItemRepository equipmentItemRepository;

    @Autowired
    private LendingDeskProfileRepository profileRepository;

    @BeforeEach
    void setUp() {
        equipmentItemRepository.deleteAll();
        profileRepository.deleteAll();
    }

    @Test
    void sampleWalkthroughEndToEnd() throws Exception {
        long profileId = createProfile(
                "Media Lab Lending Desk",
                "media-desk@example.test",
                "Camera and audio equipment",
                "[\"media\"]"
        );

        long listingId = createListing(
                "Camera CAM-014",
                "Mirrorless camera kit with battery and bag",
                "[\"camera\"]",
                profileId
        );

        mockMvc.perform(get("/api/profiles/{id}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId))
                .andExpect(jsonPath("$.name").value("Media Lab Lending Desk"))
                .andExpect(jsonPath("$.email").value("media-desk@example.test"))
                .andExpect(jsonPath("$.description").value("Camera and audio equipment"))
                .andExpect(jsonPath("$.tags", contains("media")));

        mockMvc.perform(get("/api/listings/{id}", listingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.name").value("Camera CAM-014"))
                .andExpect(jsonPath("$.description").value("Mirrorless camera kit with battery and bag"))
                .andExpect(jsonPath("$.tags", contains("camera")))
                .andExpect(jsonPath("$.ownerId").value(profileId))
                .andExpect(jsonPath("$.owner").doesNotExist());

        mockMvc.perform(get("/api/profiles/search").param("tag", "media"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(profileId));

        mockMvc.perform(get("/api/profiles/search").param("tag", "MEDIA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(profileId));

        mockMvc.perform(get("/api/listings/search").param("tag", "camera"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(listingId));

        mockMvc.perform(get("/api/listings/search").param("tag", "CaMeRa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(listingId));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(listingId))
                .andExpect(jsonPath("$[0].name").value("Camera CAM-014"))
                .andExpect(jsonPath("$[0].ownerId").value(profileId));
    }

    @Test
    void listAndSearchReturnEmptyArraysWhenNoMatches() throws Exception {
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        long profileId = createProfile(
                "Robotics Desk",
                "robotics@example.test",
                "Sensors and microcontrollers",
                "[\"robotics\", \"ROBOTICS\"]"
        );

        createListing(
                "Arduino Kit A-01",
                "Starter microcontroller kit",
                "[\"electronics\", \"ELECTRONICS\"]",
                profileId
        );

        // Distinct matching even when record contains duplicate tags differing only by case
        mockMvc.perform(get("/api/profiles/search").param("tag", "robotics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/listings/search").param("tag", "electronics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Complete tag match only (substring must not match)
        mockMvc.perform(get("/api/profiles/search").param("tag", "robot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "electr"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Existing owner with no listings returns []
        long emptyOwnerId = createProfile(
                "Quiet Desk",
                "quiet@example.test",
                "No equipment yet",
                "[\"general\"]"
        );

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", emptyOwnerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void profilePutAndPatchPreserveIdAndEnforceRules() throws Exception {
        long profileId = createProfile(
                "Media Lab Lending Desk",
                "media-desk@example.test",
                "Camera and audio equipment",
                "[\"media\"]"
        );
        createProfile(
                "Engineering Desk",
                "eng-desk@example.test",
                "Oscilloscopes and multimeters",
                "[\"electronics\"]"
        );

        // PUT full replace, keeping own email with different casing
        mockMvc.perform(put("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Media Studio Desk",
                                  "email": "MEDIA-DESK@example.test",
                                  "description": "Cameras, microphones, and lighting kits",
                                  "tags": ["media", "audio"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId))
                .andExpect(jsonPath("$.name").value("Media Studio Desk"))
                .andExpect(jsonPath("$.email").value("MEDIA-DESK@example.test"))
                .andExpect(jsonPath("$.description").value("Cameras, microphones, and lighting kits"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("media", "audio")));

        // PUT with missing required field -> 400
        mockMvc.perform(put("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Incomplete",
                                  "email": "media-desk@example.test",
                                  "tags": ["media"]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // PUT with conflicting email -> 409
        mockMvc.perform(put("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Media Studio Desk",
                                  "email": "ENG-DESK@example.test",
                                  "description": "Conflict test",
                                  "tags": ["media"]
                                }
                                """))
                .andExpect(status().isConflict());

        // PATCH single field preserves the rest
        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Updated studio description only"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(profileId))
                .andExpect(jsonPath("$.name").value("Media Studio Desk"))
                .andExpect(jsonPath("$.email").value("MEDIA-DESK@example.test"))
                .andExpect(jsonPath("$.description").value("Updated studio description only"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("media", "audio")));

        // PATCH explicit null rejected with 400 and leaves record intact
        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\": null}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/{id}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Media Studio Desk"))
                .andExpect(jsonPath("$.email").value("MEDIA-DESK@example.test"))
                .andExpect(jsonPath("$.description").value("Updated studio description only"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("media", "audio")));

        // PATCH conflicting email -> 409
        mockMvc.perform(patch("/api/profiles/{id}", profileId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"eng-desk@example.test\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void listingPutAndPatchPreserveIdAndValidateOwner() throws Exception {
        long ownerA = createProfile("Desk A", "deska@example.test", "First desk", "[\"media\"]");
        long ownerB = createProfile("Desk B", "deskb@example.test", "Second desk", "[\"audio\"]");

        long listingId = createListing(
                "Camera CAM-014",
                "Mirrorless camera kit",
                "[\"camera\"]",
                ownerA
        );

        // PUT full replace including owner reassignment
        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Camera CAM-014 Pro",
                                  "description": "Mirrorless camera with lens and tripod",
                                  "tags": ["camera", "video"],
                                  "ownerId": %d
                                }
                                """.formatted(ownerB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.name").value("Camera CAM-014 Pro"))
                .andExpect(jsonPath("$.description").value("Mirrorless camera with lens and tripod"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("camera", "video")))
                .andExpect(jsonPath("$.ownerId").value(ownerB));

        // PUT with unknown owner -> 404
        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Camera CAM-014 Pro",
                                  "description": "Mirrorless camera",
                                  "tags": ["camera"],
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());

        // PATCH single field preserves the rest
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": \"Updated kit note\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.name").value("Camera CAM-014 Pro"))
                .andExpect(jsonPath("$.description").value("Updated kit note"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("camera", "video")))
                .andExpect(jsonPath("$.ownerId").value(ownerB));

        // PATCH explicit null rejected with 400
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\": null}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\": null}"))
                .andExpect(status().isBadRequest());

        // PATCH unknown owner -> 404
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\": 88888}"))
                .andExpect(status().isNotFound());

        // Original values remain untouched after rejected patches
        mockMvc.perform(get("/api/listings/{id}", listingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Camera CAM-014 Pro"))
                .andExpect(jsonPath("$.description").value("Updated kit note"))
                .andExpect(jsonPath("$.ownerId").value(ownerB));
    }

    @Test
    void errorStatusesForInvalidMissingAndDuplicateRequests() throws Exception {
        // Invalid profile create payloads -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   ",
                                  "email": "not-an-email",
                                  "description": "desc",
                                  "tags": [""]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Blank or missing search tag -> 400
        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/listings/search"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/listings/search").param("tag", ""))
                .andExpect(status().isBadRequest());

        // Missing resources -> 404
        mockMvc.perform(get("/api/profiles/99999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/listings/99999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ghost Desk",
                                  "email": "ghost@example.test",
                                  "description": "Does not exist",
                                  "tags": ["none"]
                                }
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/listings/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Updated\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound());

        // Create listing with unknown owner -> 404
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Orphan Camera",
                                  "description": "No owner",
                                  "tags": ["camera"],
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());

        // Duplicate email (case-insensitive) -> 409
        createProfile("Media Desk", "media-desk@example.test", "Camera desk", "[\"media\"]");
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Duplicate Desk",
                                  "email": "MEDIA-DESK@EXAMPLE.TEST",
                                  "description": "Should conflict",
                                  "tags": ["media"]
                                }
                                """))
                .andExpect(status().isConflict());
    }

    private long createProfile(String name, String email, String description, String tagsJson) throws Exception {
        String body = """
                {
                  "name": "%s",
                  "email": "%s",
                  "description": "%s",
                  "tags": %s
                }
                """.formatted(name, email, description, tagsJson);

        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private long createListing(String name, String description, String tagsJson, long ownerId) throws Exception {
        String body = """
                {
                  "name": "%s",
                  "description": "%s",
                  "tags": %s,
                  "ownerId": %d
                }
                """.formatted(name, description, tagsJson, ownerId);

        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}
