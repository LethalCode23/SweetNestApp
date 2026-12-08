package com.dh.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HU contacto por WhatsApp: GET /api/contact es publico y entrega el numero solo con digitos. */
@SpringBootTest(properties = "app.contact.whatsapp=+57 300-123-4567")
@AutoConfigureMockMvc
class ContactInfoTests {

    @Autowired private MockMvc mockMvc;

    @Test
    void anonymousUserGetsSupportNumberAsDigits() throws Exception {
        mockMvc.perform(get("/api/contact"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.whatsappNumber").value("573001234567"))
                .andExpect(jsonPath("$.data.whatsappNumber", matchesPattern("^[1-9]\\d{7,14}$")))
                .andExpect(jsonPath("$.data.displayName").value("SweetNest"))
                .andExpect(jsonPath("$.data.hours").exists());
    }
}

/** Un numero mal configurado no se expone: viaja null y el front muestra "no disponible". */
@SpringBootTest(properties = "app.contact.whatsapp=12-34")
@AutoConfigureMockMvc
class ContactInfoInvalidNumberTests {

    @Autowired private MockMvc mockMvc;

    @Test
    void invalidConfiguredNumberIsReturnedAsNull() throws Exception {
        mockMvc.perform(get("/api/contact"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.whatsappNumber").doesNotExist());
    }
}
