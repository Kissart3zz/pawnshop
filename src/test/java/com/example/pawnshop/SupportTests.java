package com.example.pawnshop;

import com.example.pawnshop.config.DataInitializer;
import com.example.pawnshop.controller.*;
import com.example.pawnshop.exception.*;
import com.example.pawnshop.model.*;
import com.example.pawnshop.repository.UserRepository;
import com.example.pawnshop.service.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.List;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupportTests {
    @Test void imagesAreValidatedAndReencoded() throws Exception {
        FileService files = new FileService();
        assertNull(files.save(null)); assertNull(files.save(new MockMultipartFile("photo", new byte[0])));
        assertThrows(IllegalArgumentException.class, () -> files.save(new MockMultipartFile("photo", "no image".getBytes())));
        var huge = mock(org.springframework.web.multipart.MultipartFile.class);
        when(huge.getSize()).thenReturn(6L*1024*1024);
        assertThrows(IllegalArgumentException.class, () -> files.save(huge));
        var broken = mock(org.springframework.web.multipart.MultipartFile.class);
        when(broken.getInputStream()).thenThrow(new IOException("Test failure"));
        assertThrows(IllegalArgumentException.class, () -> files.save(broken));
        for (String format : List.of("png", "jpeg", "gif")) {
            var bytes = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, bytes);
            var upload = new MockMultipartFile("photo", "../../unsafe."+format, "image/"+format, bytes.toByteArray());
            if (format.equals("gif")) assertThrows(IllegalArgumentException.class, () -> files.save(upload));
            else {
                String url = files.save(upload); assertTrue(url.matches("/uploads/[a-f0-9-]+\\.png"));
                Path saved = Path.of(url.substring(1));
                try { assertEquals(2, ImageIO.read(saved.toFile()).getWidth()); } finally { Files.delete(saved); }
            }
        }
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(6001, 1, BufferedImage.TYPE_INT_RGB), "png", bytes);
        assertThrows(IllegalArgumentException.class, () -> files.save(new MockMultipartFile("photo", bytes.toByteArray())));
    }

    @Test void initializerDoesNotOverwriteAdmin() {
        UserRepository users = mock(UserRepository.class); PasswordEncoder encoder = mock(PasswordEncoder.class);
        DataInitializer initializer = new DataInitializer(users, encoder);
        ReflectionTestUtils.setField(initializer, "adminPassword", ""); initializer.run(); verify(users, never()).save(any());
        ReflectionTestUtils.setField(initializer, "adminPassword", "test-password");
        when(encoder.encode("test-password")).thenReturn("hash"); initializer.run();
        var capture = org.mockito.ArgumentCaptor.forClass(User.class); verify(users).save(capture.capture());
        assertEquals(Role.ADMIN, capture.getValue().getRole()); assertEquals("hash", capture.getValue().getPassword());
        when(users.existsByUsername("admin")).thenReturn(true); initializer.run(); verify(users, times(1)).save(any());
    }

    @Test void duplicateRegistrationIsFriendlyButOtherDbErrorsPropagate() {
        UserService users = mock(UserService.class); AuthController auth = new AuthController(users);
        var duplicate = new org.springframework.dao.DataIntegrityViolationException("duplicate", new SQLException("duplicate", "23505"));
        doThrow(duplicate).when(users).register("student", "secret");
        var model = new ExtendedModelMap(); assertEquals("register", auth.registerUser("student", "secret", model)); assertTrue(model.containsKey("error"));
        doThrow(new org.springframework.dao.DataIntegrityViolationException("other")).when(users).register("student", "secret");
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () -> auth.registerUser("student", "secret", model));
    }

    @Test void editingPreservesStoredPhotoAndReplacesItOnlyWithValidatedUpload() {
        PledgeService pledges = mock(PledgeService.class); FileService files = mock(FileService.class);
        PledgeController controller = new PledgeController(pledges, files);
        Pledge stored = ServiceTests.valid(); stored.setImageUrl("/uploads/old.png"); when(pledges.findById(1L)).thenReturn(stored);
        Pledge edited = ServiceTests.valid(); edited.setId(1L); edited.setImageUrl("forged");
        var errors = new BeanPropertyBindingResult(edited, "pledge");
        assertEquals("redirect:/pledges", controller.save(edited, errors, null, new ExtendedModelMap()));
        assertEquals("/uploads/old.png", edited.getImageUrl());
        var photo = new MockMultipartFile("photo", new byte[]{1}); when(files.save(photo)).thenReturn("/uploads/new.png");
        assertEquals("redirect:/pledges", controller.save(edited, errors, photo, new ExtendedModelMap()));
        assertEquals("/uploads/new.png", edited.getImageUrl()); verify(pledges, times(2)).save(edited);
    }

    @Test void errorPagesHaveSafeStatusesAndMessages() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        Exception[] errors = {
            new org.springframework.security.access.AccessDeniedException("secret"),
            new org.springframework.web.multipart.MaxUploadSizeExceededException(1),
            new org.springframework.web.multipart.MultipartException("secret"),
            new org.springframework.web.bind.MissingServletRequestParameterException("id", "Long"),
            new org.springframework.web.HttpRequestMethodNotSupportedException("PUT"),
            new IllegalArgumentException("Validation"), new IllegalArgumentException(),
            new org.springframework.dao.OptimisticLockingFailureException("secret"),
            new org.springframework.dao.DataIntegrityViolationException("secret"),
            new org.springframework.dao.DataAccessResourceFailureException("secret"), new RuntimeException("secret")
        };
        int[] statuses = {403, 413, 400, 400, 405, 400, 400, 409, 409, 503, 500};
        for (int i=0; i<errors.length; i++) {
            var page = handler.handle(errors[i]); assertEquals(statuses[i], page.getStatus().value());
            assertEquals("error", page.getViewName()); assertFalse(page.getModel().get("message").toString().contains("secret"));
        }
        var api = new ApiExceptionHandler(); assertEquals(500, api.unexpected(new RuntimeException("secret")).getStatus());
    }
}
