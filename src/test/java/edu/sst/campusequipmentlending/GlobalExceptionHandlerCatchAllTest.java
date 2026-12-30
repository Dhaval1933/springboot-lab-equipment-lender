package edu.sst.campusequipmentlending;

import edu.sst.campusequipmentlending.controller.LendingDeskProfileController;
import edu.sst.campusequipmentlending.service.LendingDeskProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LendingDeskProfileController.class)
class GlobalExceptionHandlerCatchAllTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LendingDeskProfileService profileService;

    @Test
    void unexpectedExceptionReturnsSafe500ErrorResponse() throws Exception {
        when(profileService.findAll(0, 10))
                .thenThrow(new RuntimeException("Simulated unexpected database failure"));

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Internal server error"))
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors").isMap())
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Simulated unexpected database failure")
                )));
    }
}
