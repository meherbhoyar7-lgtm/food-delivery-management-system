package com.fooddelivery.util;

import com.fooddelivery.exception.InvalidRequestException;
import org.bson.types.ObjectId;

/**
 * Validates MongoDB ObjectId strings before querying repositories so malformed path IDs
 * produce clean HTTP 400 responses instead of internal server errors.
 */
public final class ObjectIdValidator {

    private ObjectIdValidator() {
    }

    public static void validate(String id, String resourceName) {
        if (id == null || !ObjectId.isValid(id)) {
            throw new InvalidRequestException("Invalid " + resourceName + " identifier format.");
        }
    }
}
