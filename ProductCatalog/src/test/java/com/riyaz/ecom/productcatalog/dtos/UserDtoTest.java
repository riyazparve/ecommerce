package com.riyaz.ecom.productcatalog.dtos;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserDtoTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void deserializesUserResponseWithRoleObjects() throws Exception {
        String response = """
                {
                  "id": "1",
                  "name": "Demo User One",
                  "email": "demo1@example.com",
                  "role": [{"id": 1, "name": "USER"}]
                }
                """;

        UserDto user = objectMapper.readValue(response, UserDto.class);

        assertEquals("1", user.getId());
        assertEquals("USER", user.getRole().get(0).getName());
        assertEquals(1L, user.getRole().get(0).getId());
    }
}
