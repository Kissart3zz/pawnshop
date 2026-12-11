package com.example.pawnshop.service;

import com.example.pawnshop.model.Pledge;
import com.example.pawnshop.model.PledgeStatus;
import com.example.pawnshop.repository.PledgeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class PledgeService {

    private static final Logger log =
            LoggerFactory.getLogger(PledgeService.class);

    private static final BigDecimal MIN_MONEY =
            new BigDecimal("0.01");

    private static final BigDecimal MAX_MONEY =
            new BigDecimal("999999999.99");

    private static final int MAX_TEXT_LENGTH = 255;

    private final PledgeRepository pledgeRepository;

    public PledgeService(PledgeRepository pledgeRepository) {
        this.pledgeRepository = pledgeRepository;
    }

    public List<Pledge> findAll() {
        return pledgeRepository.findAll();
    }

    public Pledge findById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "Некорректный номер залога");
        }

        return pledgeRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Залог не найден"));
    }

    public void validate(Pledge pledge) {
        if (pledge == null) {
            throw new IllegalArgumentException(
                    "Не переданы данные залога");
        }

        if (pledge.getName() != null) {
            pledge.setName(pledge.getName().strip());
        }

        if (pledge.getCategory() != null) {
            pledge.setCategory(pledge.getCategory().strip());
        }

        validateText(
                pledge.getName(),
                "Название вещи",
                true
        );

        validateText(
                pledge.getCategory(),
                "Категория",
                true
        );

        validateText(
                pledge.getDescription(),
                "Описание",
                false
        );

        validateMoney(
                pledge.getAmount(),
                "Сумма займа",
                true
        );

        validateMoney(
                pledge.getSalePrice(),
                "Цена продажи",
                false
        );

        if (pledge.getPledgeDate() == null
                || pledge.getReturnDate() == null) {
            throw new IllegalArgumentException(
                    "Укажите дату приёма и срок возврата");
        }

        LocalDate today = LocalDate.now();

        if (pledge.getPledgeDate()
                .isBefore(LocalDate.of(2000, 1, 1))) {
            throw new IllegalArgumentException(
                    "Дата приёма не может быть раньше 2000 года");
        }

        if (pledge.getPledgeDate().isAfter(today)) {
            throw new IllegalArgumentException(
                    "Дата приёма не может быть в будущем");
        }

        if (pledge.getReturnDate()
                .isAfter(LocalDate.of(2100, 12, 31))) {
            throw new IllegalArgumentException(
                    "Срок возврата не может быть позже 2100 года");
        }

        if (!pledge.getReturnDate()
                .isAfter(pledge.getPledgeDate())) {
            throw new IllegalArgumentException(
                    "Срок возврата должен быть позже даты приёма");
        }

        PledgeStatus status = pledge.getStatus();

        if (status == null) {
            throw new IllegalArgumentException(
                    "Укажите статус");
        }

        if (status == PledgeStatus.FOR_SALE
                || status == PledgeStatus.SOLD) {

            if (pledge.getSalePrice() == null) {
                throw new IllegalArgumentException(
                        "Укажите цену продажи");
            }

            if (!today.isAfter(pledge.getReturnDate())) {
                throw new IllegalArgumentException(
                        "Срок возврата ещё не истёк");
            }
        }

        if (pledge.getId() == null) {
            if (status != PledgeStatus.ACTIVE) {
                throw new IllegalArgumentException(
                        "Новый залог должен иметь статус «В залоге»");
            }
        } else {
            Pledge oldPledge = findById(pledge.getId());
            PledgeStatus oldStatus = oldPledge.getStatus();

            if (!isStatusTransitionAllowed(oldStatus, status)) {
                throw new IllegalArgumentException(
                        "Недопустимое изменение статуса");
            }
        }
    }

    private void validateText(
            String value,
            String fieldName,
            boolean required) {

        if (value == null || value.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(
                        fieldName + ": заполните поле");
            }
        }

        if (value != null && value.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException(
                    fieldName + ": не более "
                            + MAX_TEXT_LENGTH + " символов");
        }
    }

    private void validateMoney(
            BigDecimal value,
            String fieldName,
            boolean required) {

        if (value == null) {
            if (required) {
                throw new IllegalArgumentException(
                        fieldName + ": укажите значение");
            }
            return;
        }

        if (value.compareTo(MIN_MONEY) < 0) {
            throw new IllegalArgumentException(
                    fieldName + ": минимальное значение — "
                            + MIN_MONEY.toPlainString());
        }

        if (value.compareTo(MAX_MONEY) > 0) {
            throw new IllegalArgumentException(
                    fieldName + ": максимальное значение — "
                            + MAX_MONEY.toPlainString());
        }

        if (value.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(
                    fieldName
                            + ": допускается не более двух знаков после запятой");
        }
    }

    private boolean isStatusTransitionAllowed(
            PledgeStatus oldStatus,
            PledgeStatus newStatus) {

        if (oldStatus == null || newStatus == null) {
            return false;
        }

        if (oldStatus == newStatus) {
            return true;
        }

        if (oldStatus == PledgeStatus.ACTIVE) {
            return newStatus == PledgeStatus.REDEEMED
                    || newStatus == PledgeStatus.FOR_SALE;
        }

        return oldStatus == PledgeStatus.FOR_SALE
                && newStatus == PledgeStatus.SOLD;
    }

    @Transactional
    public Pledge save(Pledge pledge) {
        validate(pledge);

        Pledge saved = pledgeRepository.save(pledge);

        log.info("Сохранён залог: id={}", saved.getId());

        return saved;
    }

    @Transactional
    public void deleteById(Long id) {
        Pledge pledge = findById(id);
        pledgeRepository.delete(pledge);

        log.info("Удалён залог: id={}", id);
    }

    public List<Pledge> searchAndSort(
            String keyword,
            String sort) {

        if (sort == null) {
            sort = "name";
        }

        Sort sorting = switch (sort) {
            case "amount" ->
                    Sort.by("amount").ascending();

            case "amountDesc" ->
                    Sort.by("amount").descending();

            case "salePrice" ->
                    Sort.by("salePrice").ascending();

            case "salePriceDesc" ->
                    Sort.by("salePrice").descending();

            case "pledgeDate" ->
                    Sort.by("pledgeDate").descending();

            case "returnDate" ->
                    Sort.by("returnDate").ascending();

            default ->
                    Sort.by("name").ascending();
        };

        if (keyword == null || keyword.isBlank()) {
            return pledgeRepository.findAll(sorting);
        }

        String normalizedKeyword = keyword.strip();

        return pledgeRepository
                .findByNameContainingIgnoreCaseOrCategoryContainingIgnoreCase(
                        normalizedKeyword,
                        normalizedKeyword,
                        sorting
                );
    }
}