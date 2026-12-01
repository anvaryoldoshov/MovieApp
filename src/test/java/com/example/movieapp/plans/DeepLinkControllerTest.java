package com.example.movieapp.plans;

import com.example.movieapp.entities.Series;
import com.example.movieapp.repository.SeriesRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:deeplink;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=VALUE,USER,YEAR,MONTH,DAY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "DB_USERNAME=sa", "DB_PASSWORD=", "MAIL_USERNAME=test@example.com", "MAIL_PASSWORD=x",
        "BUNNY_LIBRARY_ID=1", "PIXY_API_KEY=x", "BUNNY_API_KEY=x",
        "firebase.credentials.path=/nonexistent.json",
        "spring.task.scheduling.enabled=false"
})
@AutoConfigureMockMvc
class DeepLinkControllerTest {

    @Autowired MockMvc mvc;
    @Autowired SeriesRepo seriesRepo;

    private Series series(String title, String status) {
        Series s = new Series();
        s.setTitle(title);
        s.setStatus(status);
        s.setImagePath("/uploads/a.jpg");
        return seriesRepo.save(s);
    }

    @Test
    void assetLinksIsPublicJson() throws Exception {
        mvc.perform(get("/.well-known/assetlinks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].target.package_name").value("com.nuriddin.tarixiy_filmlar"))
                .andExpect(jsonPath("$[0].target.sha256_cert_fingerprints[0]").value(
                        "2F:49:5B:E4:0E:A3:D4:91:97:0E:C2:FE:F2:E8:F4:39:29:50:15:03:A2:9F:96:DA:72:F6:53:55:51:3B:FD:B7"))
                .andExpect(jsonPath("$[0].target.sha256_cert_fingerprints[1]").value(
                        "FC:5A:62:B7:C8:8C:71:26:71:07:A6:5A:62:AA:35:55:61:81:CB:B7:23:1D:24:8E:E2:13:0B:61:D7:05:4D:FF"));
    }

    @Test
    void seriesPageIsPublicAndEscaped() throws Exception {
        Series s = series("Usmon <b>\"G'azi\"</b>", "PUBLISHED");
        mvc.perform(get("/s/" + s.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("og:title")))
                .andExpect(content().string(containsString("Usmon &lt;b&gt;")))
                .andExpect(content().string(not(containsString("<b>\"G"))))
                .andExpect(content().string(containsString("https://api.tarixiykinolar.uz/uploads/a.jpg")))
                .andExpect(content().string(containsString("intent://tarixiykinolar.uz/s/" + s.getId())));
    }

    @Test
    void hiddenOrMissingSeriesDoesNotLeakTitle() throws Exception {
        Series s = series("Yashirin serial", "DRAFT");
        mvc.perform(get("/s/" + s.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Yashirin serial"))));
        mvc.perform(get("/s/999999")).andExpect(status().isOk());
        mvc.perform(get("/p/999999")).andExpect(status().isOk());
    }
}
