package edu.sst.campusequipmentlending;

import edu.sst.campusequipmentlending.repository.EquipmentItemRepository;
import edu.sst.campusequipmentlending.repository.LendingDeskProfileRepository;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
    void sampleWalkthroughEndToEndWithPagination() throws Exception {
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

        mockMvc.perform(get("/api/profiles/search").param("tag", "MEDIA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(profileId))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        mockMvc.perform(get("/api/listings/search").param("tag", "camera"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(listingId))
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/listings/search").param("tag", "CaMeRa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(listingId));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(listingId))
                .andExpect(jsonPath("$.content[0].name").value("Camera CAM-014"))
                .andExpect(jsonPath("$.content[0].ownerId").value(profileId))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void paginationEmptyOutOfRangeDistinctAndSortedById() throws Exception {
        // Empty collection metadata: totalPages = 0, first = true, last = true
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        long p1 = createProfile("Desk One", "desk1@example.test", "First media desk", "[\"media\", \"MEDIA\"]");
        long p2 = createProfile("Desk Two", "desk2@example.test", "Second media desk", "[\"media\"]");
        long p3 = createProfile("Desk Three", "desk3@example.test", "Third media desk", "[\"media\", \"audio\"]");
        long pEmpty = createProfile("Quiet Desk", "quiet@example.test", "No equipment listings", "[\"general\"]");

        long l1 = createListing("Camera One", "Camera kit number one", "[\"camera\", \"CAMERA\"]", p1);
        long l2 = createListing("Camera Two", "Camera kit number two", "[\"camera\"]", p1);
        long l3 = createListing("Camera Three", "Camera kit number three", "[\"camera\"]", p1);

        // GET /api/profiles paged with size=2
        mockMvc.perform(get("/api/profiles").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(p1))
                .andExpect(jsonPath("$.content[1].id").value(p2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/profiles").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(p3))
                .andExpect(jsonPath("$.content[1].id").value(pEmpty))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        // Out-of-range page when matches exist
        mockMvc.perform(get("/api/profiles").param("page", "5").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(5))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        // GET /api/profiles/search distinct count + paging
        mockMvc.perform(get("/api/profiles/search").param("tag", "media").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(p1))
                .andExpect(jsonPath("$.content[1].id").value(p2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        // GET /api/listings paged
        mockMvc.perform(get("/api/listings").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(l3))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        // GET /api/listings/search distinct count + complete tag match
        mockMvc.perform(get("/api/listings/search").param("tag", "CAMERA").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].id").value(l1))
                .andExpect(jsonPath("$.content[1].id").value(l2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/listings/search").param("tag", "cam"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        // GET /api/listings/by-owner paged + existing owner with 0 listings
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", p1).param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", pEmpty))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void bodyValidationBoundariesAndTrimmingRules() throws Exception {
        // Trimmed lengths below minimums -> 400 with field errors
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "  A  ",
                                  "email": "not-an-email",
                                  "description": "  abcd  ",
                                  "tags": ["  "]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors", hasKey("name")))
                .andExpect(jsonPath("$.errors", hasKey("email")))
                .andExpect(jsonPath("$.errors", hasKey("description")));

        // Too many tags (11) -> 400
        String elevenTags = IntStream.rangeClosed(1, 11)
                .mapToObj(i -> "\"t" + i + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Valid Desk",
                                  "email": "eleven@example.test",
                                  "description": "Valid description here",
                                  "tags": %s
                                }
                                """.formatted(elevenTags)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("tags")));

        // Boundary max exceeded: name 101, description 1001, tag 41 -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "max@example.test",
                                  "description": "%s",
                                  "tags": ["%s"]
                                }
                                """.formatted("n".repeat(101), "d".repeat(1001), "t".repeat(41))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("name")))
                .andExpect(jsonPath("$.errors", hasKey("description")));

        // Exact valid lower & upper bounds with surrounding spaces (trimmed)
        long profileId = createProfile(
                "  AB  ",
                "  valid-bounds@example.test  ",
                "  12345  ",
                "[\"  " + "x".repeat(40) + "  \"]"
        );

        mockMvc.perform(get("/api/profiles/{id}", profileId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AB"))
                .andExpect(jsonPath("$.email").value("valid-bounds@example.test"))
                .andExpect(jsonPath("$.description").value("12345"))
                .andExpect(jsonPath("$.tags", contains("x".repeat(40))));

        // Listing ownerId must be positive
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Camera One",
                                  "description": "Valid camera description",
                                  "tags": [],
                                  "ownerId": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("ownerId")));

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Camera One",
                                  "description": "Valid camera description",
                                  "tags": [],
                                  "ownerId": -1
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("ownerId")));
    }

    @Test
    void patchNoOpClearTagsExplicitNullAndPutReplace() throws Exception {
        long ownerA = createProfile("Media Lab Desk", "media@example.test", "Camera and audio gear", "[\"media\"]");
        long ownerB = createProfile("Audio Lab Desk", "audio@example.test", "Microphones and mixers", "[\"audio\"]");

        long listingId = createListing("Camera CAM-014", "Mirrorless camera kit", "[\"camera\", \"video\"]", ownerA);

        // Empty PATCH body {} is a valid no-op
        mockMvc.perform(patch("/api/profiles/{id}", ownerA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownerA))
                .andExpect(jsonPath("$.name").value("Media Lab Desk"))
                .andExpect(jsonPath("$.email").value("media@example.test"))
                .andExpect(jsonPath("$.tags", contains("media")));

        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.name").value("Camera CAM-014"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("camera", "video")))
                .andExpect(jsonPath("$.ownerId").value(ownerA));

        // PATCH tags: [] clears tags
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\": []}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", hasSize(0)))
                .andExpect(jsonPath("$.name").value("Camera CAM-014"));

        // PATCH explicit null rejected with 400 and field error, leaving stored data intact
        mockMvc.perform(patch("/api/profiles/{id}", ownerA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasKey("name")));

        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\": null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasKey("ownerId")));

        // PUT full replace preserves ID and reassigns owner
        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Camera CAM-014 Pro",
                                  "description": "Updated mirrorless kit with lens",
                                  "tags": ["camera"],
                                  "ownerId": %d
                                }
                                """.formatted(ownerB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.name").value("Camera CAM-014 Pro"))
                .andExpect(jsonPath("$.ownerId").value(ownerB));

        // PUT duplicate email on profile -> 409 Conflict with ErrorResponse
        mockMvc.perform(put("/api/profiles/{id}", ownerA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Media Lab Desk",
                                  "email": "AUDIO@example.test",
                                  "description": "Conflict email update",
                                  "tags": ["media"]
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/api/profiles/" + ownerA))
                .andExpect(jsonPath("$.errors").isMap());

        // Original profile email remains untouched
        mockMvc.perform(get("/api/profiles/{id}", ownerA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("media@example.test"));
    }

    @Test
    void parameterValidationMalformedRequestsAndFrameworkErrors() throws Exception {
        // Non-positive path IDs -> 400
        mockMvc.perform(get("/api/profiles/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasKey("id")));

        mockMvc.perform(get("/api/listings/-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("id")));

        mockMvc.perform(get("/api/listings/by-owner/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("ownerId")));

        // Invalid paging parameters -> 400
        mockMvc.perform(get("/api/profiles").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("page")));

        mockMvc.perform(get("/api/listings").param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("size")));

        mockMvc.perform(get("/api/listings").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("size")));

        // Tag query validation (missing, blank, >40 after trim -> 400; 40 trimmed -> 200)
        mockMvc.perform(get("/api/profiles/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("tag")));

        mockMvc.perform(get("/api/listings/search").param("tag", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("tag")));

        mockMvc.perform(get("/api/listings/search").param("tag", "  " + "a".repeat(41) + "  "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("tag")));

        mockMvc.perform(get("/api/listings/search").param("tag", "  " + "a".repeat(40) + "  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // Malformed JSON body -> 400
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors").isMap());

        // Wrong parameter types -> 400
        mockMvc.perform(get("/api/profiles/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("id")));

        mockMvc.perform(get("/api/profiles").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasKey("page")));

        // Valid syntax unknown IDs / owner IDs -> 404 (not empty page)
        mockMvc.perform(get("/api/profiles/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/profiles/99999"))
                .andExpect(jsonPath("$.errors").isMap());

        mockMvc.perform(get("/api/listings/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/listings/99999"));

        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/listings/by-owner/99999"));

        // Explicit null on missing ID validates first (400), while empty {} checks existence (404)
        mockMvc.perform(patch("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasKey("name")));

        mockMvc.perform(patch("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/profiles/99999"));

        mockMvc.perform(patch("/api/listings/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\": null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasKey("ownerId")));

        mockMvc.perform(patch("/api/listings/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/listings/99999"));

        // Framework HTTP errors preserved (405 Method Not Allowed, 415 Unsupported Media Type)
        mockMvc.perform(delete("/api/profiles/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.path").value("/api/profiles/1"))
                .andExpect(jsonPath("$.errors").isMap());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text payload"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors").isMap());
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
