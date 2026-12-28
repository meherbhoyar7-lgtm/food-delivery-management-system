package com.fooddelivery.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.User;
import com.fooddelivery.dto.response.FoodItemResponse;
import com.fooddelivery.dto.response.MenuResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.RestaurantResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.security.JjwtServiceImpl;
import com.fooddelivery.security.JwtAccessDeniedHandler;
import com.fooddelivery.security.JwtAuthenticationEntryPoint;
import com.fooddelivery.security.JwtAuthenticationFilter;
import com.fooddelivery.security.SecurityConfig;
import com.fooddelivery.security.UserPrincipal;
import com.fooddelivery.service.FoodItemService;
import com.fooddelivery.service.MenuService;
import com.fooddelivery.service.RestaurantService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {RestaurantController.class, MenuController.class, FoodItemController.class})
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        JjwtServiceImpl.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==",
        "app.jwt.expiration=3600000"
})
class RestaurantMenuFoodControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JjwtServiceImpl jwtService;

    @MockitoBean
    private RestaurantService restaurantService;

    @MockitoBean
    private MenuService menuService;

    @MockitoBean
    private FoodItemService foodItemService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private String ownerId;
    private String restaurantId;
    private String menuId;
    private String foodItemId;
    private String restaurantToken;
    private String customerToken;

    @BeforeEach
    void setUp() {
        ownerId = new ObjectId().toHexString();
        restaurantId = new ObjectId().toHexString();
        menuId = new ObjectId().toHexString();
        foodItemId = new ObjectId().toHexString();

        restaurantToken = issueToken(ownerId, "owner@spice.com", Role.RESTAURANT);
        customerToken = issueToken(new ObjectId().toHexString(), "cust@example.com", Role.CUSTOMER);
    }

    @Test
    void createRestaurantRequiresRestaurantRoleAndIgnoresSpoofedOwnerId() throws Exception {
        RestaurantResponse created = sampleRestaurantResponse();
        when(restaurantService.createRestaurant(eq(ownerId), any())).thenReturn(created);

        String payloadWithAttemptedOwnerId = """
                {
                  "ownerId": "spoofed-owner-id",
                  "restaurantName": "Spice Garden Kitchen",
                  "description": "Authentic Indian",
                  "cuisineTypes": ["Indian", "Biryani"],
                  "address": "42 MG Road",
                  "contactNumber": "+91 9876543210",
                  "email": "contact@spice.com",
                  "openingTime": "09:00",
                  "closingTime": "23:00",
                  "acceptingOrders": true
                }
                """;

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/restaurant/restaurants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithAttemptedOwnerId))
                .andExpect(status().isUnauthorized());

        // CUSTOMER role -> 403
        mockMvc.perform(post("/api/restaurant/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithAttemptedOwnerId))
                .andExpect(status().isForbidden());

        // RESTAURANT role -> 201 and derives ownerId from JWT principal
        mockMvc.perform(post("/api/restaurant/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithAttemptedOwnerId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(restaurantId))
                .andExpect(jsonPath("$.ownerId").value(ownerId));

        verify(restaurantService).createRestaurant(eq(ownerId), any());
    }

    @Test
    void restaurantLifecycleAndPublicBrowseWorkAndRejectInvalidObjectIdWith400() throws Exception {
        when(restaurantService.getActiveRestaurantById(restaurantId)).thenReturn(sampleRestaurantResponse());
        when(restaurantService.getActiveRestaurantById("invalid-id"))
                .thenThrow(new InvalidRequestException("Invalid restaurant identifier format."));
        when(restaurantService.updateAcceptingOrders(eq(ownerId), eq(restaurantId), any()))
                .thenReturn(sampleRestaurantResponse());
        doThrow(new ForbiddenOperationException("Not owner"))
                .when(restaurantService).deleteRestaurant(eq(ownerId), eq(restaurantId));

        // Public GET works without JWT
        mockMvc.perform(get("/api/restaurants/" + restaurantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restaurantName").value("Spice Garden Kitchen"));

        // Invalid ObjectId yields 400 (never 500)
        mockMvc.perform(get("/api/restaurants/invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Status patch works for RESTAURANT owner
        mockMvc.perform(patch("/api/restaurant/restaurants/" + restaurantId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acceptingOrders\": false}"))
                .andExpect(status().isOk());

        // Non-owner ownership error returns 403
        mockMvc.perform(delete("/api/restaurant/restaurants/" + restaurantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void menuCrudAndAuthorizationWork() throws Exception {
        MenuResponse menuResponse = new MenuResponse(
                menuId,
                restaurantId,
                "Chef Specials",
                "Signature dishes",
                true,
                Instant.now(),
                Instant.now()
        );
        when(menuService.createMenu(eq(ownerId), eq(restaurantId), any())).thenReturn(menuResponse);
        when(menuService.getActiveMenusByRestaurant(restaurantId)).thenReturn(List.of(menuResponse));
        when(menuService.updateMenu(eq(ownerId), eq(menuId), any())).thenReturn(menuResponse);
        doNothing().when(menuService).deleteMenu(ownerId, menuId);

        mockMvc.perform(post("/api/restaurant/restaurants/" + restaurantId + "/menus")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menuName\":\"Chef Specials\",\"description\":\"Signature dishes\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.menuName").value("Chef Specials"));

        mockMvc.perform(get("/api/restaurants/" + restaurantId + "/menus"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(menuId));

        mockMvc.perform(put("/api/restaurant/menus/" + menuId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menuName\":\"Updated Menu\",\"description\":\"Desc\",\"active\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/restaurant/menus/" + menuId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/restaurant/menus/" + menuId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void foodItemCrudValidationAndSearchFilterEndpointsWork() throws Exception {
        FoodItemResponse itemResponse = sampleFoodItemResponse();
        when(foodItemService.createFoodItem(eq(ownerId), eq(menuId), any())).thenReturn(itemResponse);
        when(foodItemService.getFoodItemById(foodItemId)).thenReturn(itemResponse);
        when(foodItemService.searchFoodItems("biryani", 0, 10))
                .thenReturn(new PagedResponse<>(List.of(itemResponse), 0, 10, 1, 1, true));
        when(foodItemService.filterFoodItems("Main Course", false, BigDecimal.valueOf(100), BigDecimal.valueOf(400), 0, 10))
                .thenReturn(new PagedResponse<>(List.of(itemResponse), 0, 10, 1, 1, true));
        when(restaurantService.searchRestaurants("spice", 0, 10))
                .thenReturn(new PagedResponse<>(List.of(sampleRestaurantResponse()), 0, 10, 1, 1, true));

        // Invalid price / blank name / non-positive prep time -> 400 validationErrors
        String invalidFoodPayload = """
                {
                  "name": "",
                  "category": "Main",
                  "price": -10,
                  "vegetarian": true,
                  "preparationTimeMinutes": 0
                }
                """;
        mockMvc.perform(post("/api/restaurant/menus/" + menuId + "/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidFoodPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.price").exists())
                .andExpect(jsonPath("$.validationErrors.preparationTimeMinutes").exists());

        String validFoodPayload = """
                {
                  "name": "Hyderabadi Chicken Biryani",
                  "description": "Basmati rice with spices",
                  "category": "Main Course",
                  "price": 299.00,
                  "imageUrl": "https://cdn.example.com/biryani.jpg",
                  "vegetarian": false,
                  "available": true,
                  "preparationTimeMinutes": 25
                }
                """;
        mockMvc.perform(post("/api/restaurant/menus/" + menuId + "/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validFoodPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Hyderabadi Chicken Biryani"));

        // Public search & filter endpoints
        mockMvc.perform(get("/api/restaurants/search").param("keyword", "spice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(restaurantId));

        when(restaurantService.searchRestaurants("desserts", "Mumbai", "Maharashtra", null, null, null, null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(sampleRestaurantResponse()), 0, 10, 1, 1, true));
        mockMvc.perform(get("/api/restaurants/search")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("keyword", "desserts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(restaurantId));

        when(foodItemService.searchFoodItems("desserts", "Mumbai", "Maharashtra", null, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(itemResponse), 0, 10, 1, 1, true));
        mockMvc.perform(get("/api/food-items/search")
                        .param("city", "Mumbai")
                        .param("state", "Maharashtra")
                        .param("keyword", "desserts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(foodItemId));

        mockMvc.perform(get("/api/food-items/search").param("keyword", "biryani"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(foodItemId));

        mockMvc.perform(get("/api/food-items/filter")
                        .param("category", "Main Course")
                        .param("vegetarian", "false")
                        .param("minPrice", "100")
                        .param("maxPrice", "400"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].price").value(299.0));

        // Bad numeric query parameter produces 400 (never 500)
        mockMvc.perform(get("/api/food-items/filter").param("minPrice", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/api/food-items/" + foodItemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(foodItemId));
    }

    @Test
    void restaurantMyListUpdateAndFoodItemUpdateAvailabilityDeleteWork() throws Exception {
        RestaurantResponse restaurant = sampleRestaurantResponse();
        FoodItemResponse item = sampleFoodItemResponse();

        when(restaurantService.getMyRestaurants(ownerId, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(restaurant), 0, 10, 1, 1, true));
        when(restaurantService.updateRestaurant(eq(ownerId), eq(restaurantId), any())).thenReturn(restaurant);
        when(foodItemService.getFoodItemsByRestaurant(restaurantId, 0, 10))
                .thenReturn(new PagedResponse<>(List.of(item), 0, 10, 1, 1, true));
        when(foodItemService.updateFoodItem(eq(ownerId), eq(foodItemId), any())).thenReturn(item);
        when(foodItemService.updateAvailability(eq(ownerId), eq(foodItemId), any())).thenReturn(item);
        doNothing().when(foodItemService).deleteFoodItem(ownerId, foodItemId);

        mockMvc.perform(get("/api/restaurant/restaurants/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ownerId").value(ownerId));

        String restaurantPayload = """
                {
                  "restaurantName": "Spice Garden Kitchen",
                  "description": "Authentic Indian",
                  "cuisineTypes": ["Indian"],
                  "address": "42 MG Road",
                  "contactNumber": "+91 9876543210",
                  "email": "contact@spice.com",
                  "openingTime": "09:00",
                  "closingTime": "23:00",
                  "acceptingOrders": true
                }
                """;
        mockMvc.perform(put("/api/restaurant/restaurants/" + restaurantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(restaurantPayload))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/restaurants/" + restaurantId + "/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(foodItemId));

        String foodPayload = """
                {
                  "name": "Hyderabadi Chicken Biryani",
                  "description": "Updated desc",
                  "category": "Main Course",
                  "price": 320.00,
                  "vegetarian": false,
                  "available": true,
                  "preparationTimeMinutes": 25
                }
                """;
        mockMvc.perform(put("/api/restaurant/food-items/" + foodItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(foodPayload))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/restaurant/food-items/" + foodItemId + "/availability")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"available\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/restaurant/food-items/" + foodItemId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + restaurantToken))
                .andExpect(status().isNoContent());
    }

    private String issueToken(String userId, String email, Role role) {
        User user = User.createWithRole(role.name(), email, "$2a$10$hash", "+91 9000000000", role, true);
        ReflectionTestUtils.setField(user, "id", userId);
        UserPrincipal principal = new UserPrincipal(user);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(principal);
        return jwtService.generateToken(principal);
    }

    private RestaurantResponse sampleRestaurantResponse() {
        return new RestaurantResponse(
                restaurantId,
                ownerId,
                "Spice Garden Kitchen",
                "Authentic Indian",
                List.of("indian", "biryani"),
                "42 MG Road",
                "+91 9876543210",
                "contact@spice.com",
                LocalTime.of(9, 0),
                LocalTime.of(23, 0),
                0.0,
                true,
                true,
                Instant.now(),
                Instant.now()
        );
    }

    private FoodItemResponse sampleFoodItemResponse() {
        return new FoodItemResponse(
                foodItemId,
                restaurantId,
                menuId,
                "Hyderabadi Chicken Biryani",
                "Basmati rice with spices",
                "Main Course",
                new BigDecimal("299.00"),
                "https://cdn.example.com/biryani.jpg",
                false,
                true,
                25,
                Instant.now(),
                Instant.now()
        );
    }
}
