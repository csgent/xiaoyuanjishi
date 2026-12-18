package com.csu.loop.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Arrays;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DtoValidationTest {

    private static Validator validator;

    @BeforeClass
    public static void setUpValidator() {
        validator = Validation.byDefaultProvider()
                .configure()
                .messageInterpolator(new ParameterMessageInterpolator())
                .buildValidatorFactory()
                .getValidator();
    }

    @Test
    public void loginRejectsBlankAccountAndPassword() {
        LoginRequest request = new LoginRequest();
        request.setAccount(" ");
        request.setPassword("");
        assertEquals(2, validator.validate(request).size());
    }

    @Test
    public void itemRequestAcceptsPartialUpdateAndBoundedImages() {
        ItemRequest partial = new ItemRequest();
        assertTrue(validator.validate(partial).isEmpty());

        ItemRequest invalid = new ItemRequest();
        invalid.setTitle("abc");
        invalid.setCategoryId(0);
        invalid.setImages(Arrays.asList("1", "2", "3", "4", "5", "6", "7"));
        Set<ConstraintViolation<ItemRequest>> violations = validator.validate(invalid);
        assertEquals(3, violations.size());

        ItemRequest valid = new ItemRequest();
        valid.setTitle("二手教材");
        valid.setCategoryId(1);
        assertTrue(validator.validate(valid).isEmpty());
    }

    @Test
    public void itemStatusAllowsQueryFallbackButRejectsInvalidValue() {
        ItemStatusRequest empty = new ItemStatusRequest();
        assertTrue(validator.validate(empty).isEmpty());

        ItemStatusRequest invalid = new ItemStatusRequest();
        invalid.setStatus(2);
        assertEquals(1, validator.validate(invalid).size());
    }

    @Test
    public void skillPublishRequiresAtLeastOneTagGroup() {
        SkillPublishRequest empty = new SkillPublishRequest();
        assertEquals(1, validator.validate(empty).size());

        SkillPublishRequest valid = new SkillPublishRequest();
        valid.setOfferTags("Java");
        assertTrue(validator.validate(valid).isEmpty());
    }

    @Test
    public void appointmentCreateValidatesRequiredFields() {
        AppointmentCreateRequest request = new AppointmentCreateRequest();
        assertEquals(4, validator.validate(request).size());
    }

    @Test
    public void orderExchangeRequiresBothItems() {
        OrderExchangeRequest request = new OrderExchangeRequest();
        request.setTargetItemId(1);
        assertEquals(1, validator.validate(request).size());
    }

    @Test
    public void donationReviewValidatesStatusRange() {
        DonationReviewRequest request = new DonationReviewRequest();
        request.setStatus(3);
        assertEquals(1, validator.validate(request).size());
    }
}
