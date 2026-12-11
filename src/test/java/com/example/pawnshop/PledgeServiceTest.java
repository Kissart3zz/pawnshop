package com.example.pawnshop;

import com.example.pawnshop.model.Pledge;
import com.example.pawnshop.model.PledgeStatus;
import com.example.pawnshop.repository.PledgeRepository;
import com.example.pawnshop.service.PledgeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PledgeServiceTest {

    @Mock
    private PledgeRepository pledgeRepository;

    @InjectMocks
    private PledgeService pledgeService;

    // Создаём корректный залог для тестов.
    private Pledge createPledge() {
        Pledge pledge = new Pledge();
        pledge.setName("Часы");
        pledge.setCategory("Украшения");
        pledge.setAmount(new BigDecimal("1000.00"));
        pledge.setPledgeDate(LocalDate.now().minusDays(10));
        pledge.setReturnDate(LocalDate.now().minusDays(1));
        pledge.setStatus(PledgeStatus.ACTIVE);
        return pledge;
    }

    @Test
    void saveAcceptsValidPledge() {
        Pledge pledge = createPledge();

        when(pledgeRepository.save(pledge)).thenReturn(pledge);

        Pledge saved = pledgeService.save(pledge);

        assertSame(pledge, saved);
        verify(pledgeRepository).save(pledge);
    }

    @Test
    void saveRemovesSpacesFromNameAndCategory() {
        Pledge pledge = createPledge();
        pledge.setName("  Часы  ");
        pledge.setCategory("  Украшения  ");

        when(pledgeRepository.save(pledge)).thenReturn(pledge);

        pledgeService.save(pledge);

        assertEquals("Часы", pledge.getName());
        assertEquals("Украшения", pledge.getCategory());
    }

    @Test
    void saveRejectsEmptyName() {
        Pledge pledge = createPledge();
        pledge.setName(" ");

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );

        verify(pledgeRepository, never()).save(any(Pledge.class));
    }

    @Test
    void saveRejectsNegativeAmount() {
        Pledge pledge = createPledge();
        pledge.setAmount(new BigDecimal("-100"));

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );

        verify(pledgeRepository, never()).save(any(Pledge.class));
    }

    @Test
    void saveRejectsMoreThanTwoDecimalPlaces() {
        Pledge pledge = createPledge();
        pledge.setAmount(new BigDecimal("100.123"));

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );
    }

    @Test
    void saveRejectsFuturePledgeDate() {
        Pledge pledge = createPledge();
        pledge.setPledgeDate(LocalDate.now().plusDays(1));
        pledge.setReturnDate(LocalDate.now().plusDays(10));

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );
    }

    @Test
    void saveRejectsReturnDateBeforePledgeDate() {
        Pledge pledge = createPledge();
        pledge.setReturnDate(pledge.getPledgeDate().minusDays(1));

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );
    }

    @Test
    void newPledgeMustBeActive() {
        Pledge pledge = createPledge();
        pledge.setStatus(PledgeStatus.REDEEMED);

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );
    }

    @Test
    void activePledgeCanBeRedeemed() {
        Pledge stored = createPledge();
        stored.setId(1L);

        Pledge edited = createPledge();
        edited.setId(1L);
        edited.setStatus(PledgeStatus.REDEEMED);

        when(pledgeRepository.findById(1L))
                .thenReturn(Optional.of(stored));
        when(pledgeRepository.save(edited)).thenReturn(edited);

        Pledge saved = pledgeService.save(edited);

        assertEquals(PledgeStatus.REDEEMED, saved.getStatus());
        verify(pledgeRepository).save(edited);
    }

    @Test
    void redeemedPledgeCannotBecomeActive() {
        Pledge stored = createPledge();
        stored.setId(1L);
        stored.setStatus(PledgeStatus.REDEEMED);

        Pledge edited = createPledge();
        edited.setId(1L);
        edited.setStatus(PledgeStatus.ACTIVE);

        when(pledgeRepository.findById(1L))
                .thenReturn(Optional.of(stored));

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(edited)
        );

        verify(pledgeRepository, never()).save(any(Pledge.class));
    }

    @Test
    void expiredPledgeCanBePutUpForSale() {
        Pledge stored = createPledge();
        stored.setId(1L);

        Pledge edited = createPledge();
        edited.setId(1L);
        edited.setStatus(PledgeStatus.FOR_SALE);
        edited.setSalePrice(new BigDecimal("1500.00"));

        when(pledgeRepository.findById(1L))
                .thenReturn(Optional.of(stored));
        when(pledgeRepository.save(edited)).thenReturn(edited);

        Pledge saved = pledgeService.save(edited);

        assertEquals(PledgeStatus.FOR_SALE, saved.getStatus());
        verify(pledgeRepository).save(edited);
    }

    @Test
    void saleRequiresPrice() {
        Pledge pledge = createPledge();
        pledge.setId(1L);
        pledge.setStatus(PledgeStatus.FOR_SALE);
        pledge.setSalePrice(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );
    }

    @Test
    void saleRequiresExpiredReturnDate() {
        Pledge pledge = createPledge();
        pledge.setId(1L);
        pledge.setStatus(PledgeStatus.FOR_SALE);
        pledge.setSalePrice(new BigDecimal("1500.00"));
        pledge.setReturnDate(LocalDate.now().plusDays(5));

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.save(pledge)
        );
    }

    @Test
    void findByIdReturnsExistingPledge() {
        Pledge pledge = createPledge();

        when(pledgeRepository.findById(1L))
                .thenReturn(Optional.of(pledge));

        assertSame(pledge, pledgeService.findById(1L));
    }

    @Test
    void findByIdRejectsMissingPledge() {
        when(pledgeRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> pledgeService.findById(99L)
        );
    }

    @Test
    void deleteRemovesExistingPledge() {
        Pledge pledge = createPledge();

        when(pledgeRepository.findById(1L))
                .thenReturn(Optional.of(pledge));

        pledgeService.deleteById(1L);

        verify(pledgeRepository).delete(pledge);
    }
}