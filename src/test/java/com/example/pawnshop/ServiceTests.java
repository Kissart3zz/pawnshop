package com.example.pawnshop;

import com.example.pawnshop.model.*;
import com.example.pawnshop.repository.*;
import com.example.pawnshop.service.*;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServiceTests {
    PledgeRepository pledges = mock(PledgeRepository.class);
    UserRepository users = mock(UserRepository.class);
    PasswordEncoder encoder = mock(PasswordEncoder.class);
    PledgeService service = new PledgeService(pledges);
    UserService userService = new UserService(users, encoder);

    static Pledge valid() {
        Pledge p = new Pledge();
        p.setName(" Watch "); p.setCategory(" Gold "); p.setDescription("Working");
        p.setAmount(new BigDecimal("100.00"));
        p.setPledgeDate(LocalDate.now().minusDays(10)); p.setReturnDate(LocalDate.now().minusDays(1));
        return p;
    }

    @Test void savesValidPledgeAndDeletesExisting() {
        Pledge p = valid(); when(pledges.save(p)).thenReturn(p);
        assertSame(p, service.save(p)); assertEquals("Watch", p.getName()); assertEquals("Gold", p.getCategory());
        when(pledges.findById(1L)).thenReturn(Optional.of(p));
        assertSame(p, service.findById(1L)); service.deleteById(1L); verify(pledges).delete(p);
        when(pledges.findAll()).thenReturn(List.of(p)); assertEquals(List.of(p), service.findAll());
        for (Long id : Arrays.asList(null, 0L, -1L, 2L)) assertThrows(IllegalArgumentException.class, () -> service.findById(id));
    }

    @Test void rejectsInvalidFieldsBeforeSaving() {
        List<Consumer<Pledge>> invalid = List.of(
            p -> p.setName(null), p -> p.setName(" "), p -> p.setName("x".repeat(256)),
            p -> p.setCategory(null), p -> p.setCategory(" "), p -> p.setDescription("x".repeat(256)),
            p -> p.setAmount(null), p -> p.setAmount(BigDecimal.ZERO),
            p -> p.setAmount(new BigDecimal("1000000000")), p -> p.setAmount(new BigDecimal("1.001")),
            p -> p.setSalePrice(BigDecimal.ZERO), p -> p.setPledgeDate(null), p -> p.setReturnDate(null),
            p -> p.setPledgeDate(LocalDate.now().plusDays(1)), p -> p.setReturnDate(p.getPledgeDate()),
            p -> p.setStatus(null), p -> p.setStatus(PledgeStatus.REDEEMED),
            p -> p.setStatus(PledgeStatus.FOR_SALE),
            p -> {p.setStatus(PledgeStatus.SOLD); p.setSalePrice(BigDecimal.TEN); p.setReturnDate(LocalDate.now());}
        );
        assertThrows(IllegalArgumentException.class, () -> service.validate(null));
        for (Consumer<Pledge> mutation : invalid) {
            Pledge p = valid(); mutation.accept(p);
            assertThrows(IllegalArgumentException.class, () -> service.save(p));
        }
        verify(pledges, never()).save(any());
    }

    @Test void statusTransitionMatrix() {
        for (PledgeStatus old : PledgeStatus.values()) for (PledgeStatus next : PledgeStatus.values()) {
            Pledge stored = valid(); stored.setStatus(old);
            when(pledges.findById(1L)).thenReturn(Optional.of(stored));
            Pledge edited = valid(); edited.setId(1L); edited.setStatus(next); edited.setSalePrice(BigDecimal.TEN);
            boolean allowed = old == next || old == PledgeStatus.ACTIVE && (next == PledgeStatus.REDEEMED || next == PledgeStatus.FOR_SALE)
                || old == PledgeStatus.FOR_SALE && next == PledgeStatus.SOLD;
            if (allowed) assertDoesNotThrow(() -> service.validate(edited));
            else assertThrows(IllegalArgumentException.class, () -> service.validate(edited));
        }
    }

    @Test void searchUsesOnlyAllowedSortsAndTrimsKeyword() {
        Map<String, Sort> sorts = new LinkedHashMap<>();
        sorts.put("amount", Sort.by("amount")); sorts.put("amountDesc", Sort.by("amount").descending());
        sorts.put("salePrice", Sort.by("salePrice")); sorts.put("salePriceDesc", Sort.by("salePrice").descending());
        sorts.put("pledgeDate", Sort.by("pledgeDate").descending()); sorts.put("returnDate", Sort.by("returnDate"));
        sorts.put("unexpected", Sort.by("name")); sorts.put(null, Sort.by("name"));
        sorts.forEach((key, expected) -> {
            service.searchAndSort(" watch ", key);
            verify(pledges, atLeastOnce()).findByNameContainingIgnoreCaseOrCategoryContainingIgnoreCase("watch", "watch", expected);
        });
        service.searchAndSort(null, null); service.searchAndSort(" ", "name");
        verify(pledges, times(2)).findAll(Sort.by("name"));
    }

    @Test void registrationHashesPasswordAndNeverGrantsAdmin() {
        when(encoder.encode("secret123")).thenReturn("hash"); userService.register(" student ", "secret123");
        var captor = org.mockito.ArgumentCaptor.forClass(User.class); verify(users).saveAndFlush(captor.capture());
        assertEquals("student", captor.getValue().getUsername()); assertEquals("hash", captor.getValue().getPassword());
        assertEquals(Role.USER, captor.getValue().getRole());
        for (String name : Arrays.asList(null, " ", "x".repeat(51), "AdMiN"))
            assertThrows(IllegalArgumentException.class, () -> userService.register(name, "secret123"));
        for (String pass : Arrays.asList(null, " ", "12345", "я".repeat(37)))
            assertThrows(IllegalArgumentException.class, () -> userService.register("student", pass));
        when(users.existsByUsername("taken")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> userService.register("taken", "secret123"));
    }

    @Test void rolesAndUserDetails() {
        User user = new User(); user.setId(1L); user.setUsername("student"); user.setPassword("hash");
        when(users.findById(1L)).thenReturn(Optional.of(user));
        userService.changeRole(1L, Role.EMPLOYEE); assertEquals(Role.EMPLOYEE, user.getRole()); verify(users).save(user);
        assertThrows(IllegalArgumentException.class, () -> userService.changeRole(1L, null));
        user.setUsername("admin"); assertThrows(IllegalArgumentException.class, () -> userService.changeRole(1L, Role.USER));
        userService.changeRole(1L, Role.ADMIN);
        for (Long id : Arrays.asList(null, 0L, 2L)) assertThrows(IllegalArgumentException.class, () -> userService.findById(id));
        when(users.findAll()).thenReturn(List.of(user)); assertEquals(List.of(user), userService.findAll());
        when(users.count()).thenReturn(1L); assertEquals(1L, userService.count());
        when(users.findByUsername("admin")).thenReturn(Optional.of(user));
        var details = new CustomUserDetailsService(users).loadUserByUsername("admin");
        assertEquals("hash", details.getPassword()); assertEquals("ROLE_ADMIN", details.getAuthorities().iterator().next().getAuthority());
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> new CustomUserDetailsService(users).loadUserByUsername("missing"));
    }
}
