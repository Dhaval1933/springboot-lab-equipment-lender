package edu.sst.campusequipmentlending;

import edu.sst.campusequipmentlending.dto.EquipmentItemCreateRequest;
import edu.sst.campusequipmentlending.dto.EquipmentItemPageResponse;
import edu.sst.campusequipmentlending.dto.EquipmentItemResponse;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileCreateRequest;
import edu.sst.campusequipmentlending.dto.LendingDeskProfilePageResponse;
import edu.sst.campusequipmentlending.dto.LendingDeskProfileResponse;
import edu.sst.campusequipmentlending.service.EquipmentItemService;
import edu.sst.campusequipmentlending.service.LendingDeskProfileService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceRestartIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void recordsSurviveApplicationRestart() {
        String dbUrl = "jdbc:h2:file:" + tempDir.resolve("restart-test").toAbsolutePath() + ";DB_CLOSE_DELAY=-1";

        Long savedProfileId;
        Long savedListingId;

        try (ConfigurableApplicationContext firstContext = startContext(dbUrl)) {
            LendingDeskProfileService profileService = firstContext.getBean(LendingDeskProfileService.class);
            EquipmentItemService equipmentItemService = firstContext.getBean(EquipmentItemService.class);

            LendingDeskProfileResponse profile = profileService.create(new LendingDeskProfileCreateRequest(
                    "Media Lab Lending Desk",
                    "media-desk@example.test",
                    "Camera and audio equipment",
                    List.of("media")
            ));

            EquipmentItemResponse listing = equipmentItemService.create(new EquipmentItemCreateRequest(
                    "Camera CAM-014",
                    "Mirrorless camera kit with battery and bag",
                    List.of("camera"),
                    profile.id()
            ));

            savedProfileId = profile.id();
            savedListingId = listing.id();

            assertNotNull(savedProfileId);
            assertNotNull(savedListingId);
        }

        try (ConfigurableApplicationContext secondContext = startContext(dbUrl)) {
            LendingDeskProfileService profileService = secondContext.getBean(LendingDeskProfileService.class);
            EquipmentItemService equipmentItemService = secondContext.getBean(EquipmentItemService.class);

            LendingDeskProfileResponse reloadedProfile = profileService.findById(savedProfileId);
            assertEquals("Media Lab Lending Desk", reloadedProfile.name());
            assertEquals("media-desk@example.test", reloadedProfile.email());
            assertEquals("Camera and audio equipment", reloadedProfile.description());
            assertEquals(List.of("media"), reloadedProfile.tags());

            LendingDeskProfilePageResponse profilePage = profileService.findAll(0, 10);
            assertEquals(1, profilePage.totalElements());
            assertEquals(1, profilePage.totalPages());
            assertTrue(profilePage.first());
            assertTrue(profilePage.last());

            LendingDeskProfilePageResponse profileSearch = profileService.searchByTag("MEDIA", 0, 10);
            assertEquals(1, profileSearch.totalElements());

            EquipmentItemResponse reloadedListing = equipmentItemService.findById(savedListingId);
            assertEquals("Camera CAM-014", reloadedListing.name());
            assertEquals("Mirrorless camera kit with battery and bag", reloadedListing.description());
            assertEquals(List.of("camera"), reloadedListing.tags());
            assertEquals(savedProfileId, reloadedListing.ownerId());

            EquipmentItemPageResponse listingPage = equipmentItemService.findAll(0, 10);
            assertEquals(1, listingPage.totalElements());
            assertEquals(1, listingPage.totalPages());
            assertTrue(listingPage.first());
            assertTrue(listingPage.last());

            assertEquals(1, equipmentItemService.searchByTag("CaMeRa", 0, 10).totalElements());
            assertEquals(1, equipmentItemService.findByOwnerId(savedProfileId, 0, 10).totalElements());
        }
    }

    private ConfigurableApplicationContext startContext(String dbUrl) {
        return SpringApplication.run(
                CampusEquipmentLendingApplication.class,
                "--spring.main.web-application-type=none",
                "--spring.datasource.url=" + dbUrl,
                "--spring.datasource.driver-class-name=org.h2.Driver",
                "--spring.datasource.username=sa",
                "--spring.datasource.password=",
                "--spring.jpa.hibernate.ddl-auto=update",
                "--spring.jpa.open-in-view=false"
        );
    }
}
