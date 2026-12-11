package com.example.pawnshop.controller;

import com.example.pawnshop.model.Pledge;
import com.example.pawnshop.model.PledgeStatus;
import com.example.pawnshop.service.PledgeService;
import com.example.pawnshop.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Controller
public class PageController {

    private final PledgeService pledgeService;
    private final UserService userService;

    public PageController(
            PledgeService pledgeService,
            UserService userService) {

        this.pledgeService = pledgeService;
        this.userService = userService;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/pledges";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }

    @GetMapping("/statistics")
    public String statistics(Model model) {
        List<Pledge> pledges = pledgeService.findAll();

        long active = 0;
        long redeemed = 0;
        long forSale = 0;
        long sold = 0;

        long totalActiveDays = 0;
        long datedActivePledges = 0;

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal activeAmount = BigDecimal.ZERO;

        LocalDate today = LocalDate.now();

        for (Pledge pledge : pledges) {
            totalAmount = totalAmount.add(pledge.getAmount());

            if (pledge.getStatus() == PledgeStatus.ACTIVE) {
                active++;
                activeAmount = activeAmount.add(pledge.getAmount());

                LocalDate pledgeDate = pledge.getPledgeDate();

                if (pledgeDate != null && !pledgeDate.isAfter(today)) {
                    totalActiveDays +=
                            ChronoUnit.DAYS.between(pledgeDate, today);

                    datedActivePledges++;
                }

            } else if (pledge.getStatus() == PledgeStatus.REDEEMED) {
                redeemed++;

            } else if (pledge.getStatus() == PledgeStatus.FOR_SALE) {
                forSale++;

            } else if (pledge.getStatus() == PledgeStatus.SOLD) {
                sold++;
            }
        }

        BigDecimal averageActiveDays = null;

        if (datedActivePledges > 0) {
            averageActiveDays = BigDecimal.valueOf(totalActiveDays)
                    .divide(
                            BigDecimal.valueOf(datedActivePledges),
                            1,
                            RoundingMode.HALF_UP
                    );
        }

        model.addAttribute("totalUsers", userService.count());
        model.addAttribute("totalPledges", pledges.size());
        model.addAttribute("active", active);
        model.addAttribute("redeemed", redeemed);
        model.addAttribute("forSale", forSale);
        model.addAttribute("sold", sold);
        model.addAttribute("totalAmount", totalAmount);
        model.addAttribute("activeAmount", activeAmount);
        model.addAttribute("averageActiveDays", averageActiveDays);

        return "statistics";
    }
}