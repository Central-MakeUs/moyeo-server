package com.moyeo.controller.place;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moyeo.controller.TestMemberFactory;
import com.moyeo.departure.DeparturePlaceType;
import com.moyeo.domain.place.SavedPlaceCategory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class MyPlaceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestMemberFactory testMemberFactory;

    @Test
    void savedPlaceApisRequireMemberAuthentication() throws Exception {
        mockMvc.perform(get("/api/me/places"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void memberCanCreateListRenameAndDeleteSavedPlacesWithDuplicates() throws Exception {
        String accessToken = signupAndGetAccessToken("saved-place-crud");

        JsonNode first = savePlace(accessToken, "  회사  ");
        JsonNode duplicate = savePlace(accessToken, "회사 근처");

        mockMvc.perform(get("/api/me/places")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places.length()").value(2))
                .andExpect(jsonPath("$.places[0].id").value(duplicate.get("id").asLong()))
                .andExpect(jsonPath("$.places[1].id").value(first.get("id").asLong()))
                .andExpect(jsonPath("$.places[1].alias").value("회사"));

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", first.get("id").asLong())
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("alias", "  새 회사  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alias").value("새 회사"))
                .andExpect(jsonPath("$.category").value("OTHER"))
                .andExpect(jsonPath("$.displayName").value("강남파이낸스센터"))
                .andExpect(jsonPath("$.latitude").value(37.500028))
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist());

        mockMvc.perform(delete("/api/me/places/{savedPlaceId}", first.get("id").asLong())
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(get("/api/me/places")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places.length()").value(1))
                .andExpect(jsonPath("$.places[0].id").value(duplicate.get("id").asLong()));
    }

    @Test
    void memberCannotRenameOrDeleteAnotherMembersSavedPlace() throws Exception {
        String ownerToken = signupAndGetAccessToken("saved-place-owner");
        String otherToken = signupAndGetAccessToken("saved-place-other");
        long savedPlaceId = savePlace(ownerToken, "집").get("id").asLong();

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("alias", "침범", "category", "WORK"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SAVED_PLACE_NOT_FOUND"));

        mockMvc.perform(delete("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SAVED_PLACE_NOT_FOUND"));

        mockMvc.perform(get("/api/me/places")
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[0].id").value(savedPlaceId))
                .andExpect(jsonPath("$.places[0].alias").value("집"))
                .andExpect(jsonPath("$.places[0].category").value("OTHER"));
    }

    @Test
    void memberCanUpdateAliasAndCategoryWithoutChangingTheLocation() throws Exception {
        String accessToken = signupAndGetAccessToken("saved-place-update");
        long savedPlaceId = savePlace(accessToken, "집", SavedPlaceCategory.HOME).get("id").asLong();

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "alias": "  새 회사  ", "category": "WORK" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedPlaceId))
                .andExpect(jsonPath("$.alias").value("새 회사"))
                .andExpect(jsonPath("$.category").value("WORK"))
                .andExpect(jsonPath("$.type").value("PLACE"))
                .andExpect(jsonPath("$.displayName").value("강남파이낸스센터"))
                .andExpect(jsonPath("$.address").value("서울 강남구 테헤란로 152"))
                .andExpect(jsonPath("$.roadAddress").value("서울 강남구 테헤란로 152"))
                .andExpect(jsonPath("$.jibunAddress").value("서울 강남구 역삼동 737"))
                .andExpect(jsonPath("$.latitude").value(37.500028))
                .andExpect(jsonPath("$.longitude").value(127.036502));

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "alias": "회사 별칭" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alias").value("회사 별칭"))
                .andExpect(jsonPath("$.category").value("WORK"));

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "alias": "회사", "category": null }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("WORK"));

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "alias": "카페", "category": "OTHER" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("OTHER"));

        mockMvc.perform(get("/api/me/places")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[0].id").value(savedPlaceId))
                .andExpect(jsonPath("$.places[0].alias").value("카페"))
                .andExpect(jsonPath("$.places[0].category").value("OTHER"));
    }

    @Test
    void savedPlaceCreationAndListReturnMemberSelectedCategories() throws Exception {
        String accessToken = signupAndGetAccessToken("saved-place-category");
        JsonNode home = savePlace(accessToken, "home", SavedPlaceCategory.HOME);
        JsonNode work = savePlace(accessToken, "work", SavedPlaceCategory.WORK);

        mockMvc.perform(get("/api/me/places")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[0].id").value(work.get("id").asLong()))
                .andExpect(jsonPath("$.places[0].category").value("WORK"))
                .andExpect(jsonPath("$.places[1].id").value(home.get("id").asLong()))
                .andExpect(jsonPath("$.places[1].category").value("HOME"));
    }

    @Test
    void createAndRenameValidatePlaceInput() throws Exception {
        String accessToken = signupAndGetAccessToken("saved-place-validation");

        SavePlaceRequest invalidRequest = new SavePlaceRequest(
                "",
                SavedPlaceCategory.OTHER,
                DeparturePlaceType.PLACE,
                "강남파이낸스센터",
                "서울 강남구 테헤란로 152",
                null,
                null,
                BigDecimal.valueOf(91),
                BigDecimal.valueOf(127.036502)
        );
        mockMvc.perform(post("/api/me/places")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_VALIDATION_FAILED"));

        long savedPlaceId = savePlace(accessToken, "집").get("id").asLong();
        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"alias\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_VALIDATION_FAILED"));

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "alias": "카페", "category": "INVALID" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("COMMON_MALFORMED_REQUEST"));

        mockMvc.perform(patch("/api/me/places/{savedPlaceId}", savedPlaceId)
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "alias": "카페", "category": 1 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_MALFORMED_REQUEST"));

        mockMvc.perform(get("/api/me/places")
                        .header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.places[0].alias").value("집"))
                .andExpect(jsonPath("$.places[0].category").value("OTHER"));
    }

    @Test
    void savedPlaceCreationDefaultsMissingCategoryToOther() throws Exception {
        String accessToken = signupAndGetAccessToken("saved-place-missing-category");

        mockMvc.perform(post("/api/me/places")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "alias": "home",
                                  "type": "PLACE",
                                  "displayName": "home",
                                  "address": "Seoul",
                                  "latitude": 37.5,
                                  "longitude": 127.0
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("OTHER"));
    }

    @Test
    void openApiPublishesSavedPlaceCrudContract() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['paths']['/api/me/places']['get']").exists())
                .andExpect(jsonPath("$['paths']['/api/me/places']['post']['description']",
                        containsString("중복 저장을 허용")))
                .andExpect(jsonPath("$['paths']['/api/me/places']['post']['description']",
                        containsString("원본 검색 결과")))
                .andExpect(jsonPath("$['paths']['/api/me/places']['get']['description']",
                        containsString("저장 시각이 같으면")))
                .andExpect(jsonPath("$['paths']['/api/me/places/{savedPlaceId}']['patch']").exists())
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['required']", hasItem("alias")))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['required']", not(hasItem("category"))))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['alias']['minLength']").value(1))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['alias']['maxLength']").value(30))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['type']", hasItem("string")))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['type']", hasItem("null")))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['enum']", hasItem("HOME")))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['enum']", hasItem("WORK")))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['enum']", hasItem("OTHER")))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['enum']", hasItem(nullValue())))
                .andExpect(jsonPath("$['components']['schemas']['RenameSavedPlaceRequest']['properties']['category']['enum']", hasSize(4)))
                .andExpect(jsonPath("$['paths']['/api/me/places/{savedPlaceId}']['patch']['requestBody']['content']['application/json']['examples']['WORK']['value']['category']").value("WORK"))
                .andExpect(jsonPath("$['paths']['/api/me/places/{savedPlaceId}']['patch']['responses']['400']['content']['application/problem+json']['examples']['COMMON_MALFORMED_REQUEST']['value']['code']").value("COMMON_MALFORMED_REQUEST"))
                .andExpect(jsonPath("$['paths']['/api/me/places/{savedPlaceId}']['patch']['responses']['200']['headers']['X-Trace-Id']['schema']['format']").value("uuid"))
                .andExpect(jsonPath("$['paths']['/api/me/places/{savedPlaceId}']['delete']").exists())
                .andExpect(jsonPath("$['paths']['/api/me/places']['get']['security'][0]['bearerAuth']").exists())
                .andExpect(jsonPath("$['components']['schemas']['SavePlaceRequest']['required']",
                        hasItem("alias")))
                .andExpect(jsonPath("$['components']['schemas']['SavePlaceRequest']['required']",
                        not(hasItem("category"))))
                .andExpect(jsonPath("$['components']['schemas']['SavePlaceRequest']['properties']['category']['enum']",
                        hasItem("HOME")))
                .andExpect(jsonPath("$['components']['schemas']['SavedPlaceResponse']['properties']['category']['enum']",
                        hasItem("HOME")))
                .andExpect(jsonPath("$['paths']['/api/me/places']['post']['requestBody']['content']['application/json']['examples']['WORK']['value']['category']")
                        .value("WORK"))
                .andExpect(jsonPath("$['components']['schemas']['SavePlaceRequest']['properties']['type']['description']",
                        containsString("STATION")));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['paths']['/api/me/places']['post']['description']",
                        containsString("category")));
    }

    private JsonNode savePlace(String accessToken, String alias) throws Exception {
        return savePlace(accessToken, alias, SavedPlaceCategory.OTHER);
    }

    private JsonNode savePlace(String accessToken, String alias, SavedPlaceCategory category) throws Exception {
        SavePlaceRequest request = new SavePlaceRequest(
                alias,
                category,
                DeparturePlaceType.PLACE,
                "강남파이낸스센터",
                "서울 강남구 테헤란로 152",
                "서울 강남구 테헤란로 152",
                "서울 강남구 역삼동 737",
                new BigDecimal("37.500028"),
                new BigDecimal("127.036502")
        );
        String response = mockMvc.perform(post("/api/me/places")
                        .header("Authorization", bearer(accessToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alias").value(alias.strip()))
                .andExpect(jsonPath("$.category").value(category.name()))
                .andExpect(jsonPath("$.type").value("PLACE"))
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response);
    }

    private String signupAndGetAccessToken(String loginId) throws Exception {
        return testMemberFactory.createAccessToken(loginId);
    }

    private String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }
}
