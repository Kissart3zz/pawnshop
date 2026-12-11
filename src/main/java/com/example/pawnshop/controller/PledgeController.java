package com.example.pawnshop.controller;

import com.example.pawnshop.model.Pledge;
import com.example.pawnshop.model.PledgeStatus;
import com.example.pawnshop.service.FileService;
import com.example.pawnshop.service.PledgeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/pledges")
public class PledgeController {

    private final PledgeService pledgeService;
    private final FileService fileService;

    public PledgeController(
            PledgeService pledgeService,
            FileService fileService) {

        this.pledgeService = pledgeService;
        this.fileService = fileService;
    }

    @GetMapping
    public String list(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "name") String sort,
            HttpServletRequest request,
            Model model) {

        boolean admin = request.isUserInRole("ADMIN");
        boolean staff = admin || request.isUserInRole("EMPLOYEE");

        if (!staff && !List.of(
                "name", "salePrice", "salePriceDesc"
        ).contains(sort)) {
            sort = "name";
        }

        List<Pledge> pledges =
                pledgeService.searchAndSort(keyword, sort);

        if (!staff) {
            List<Pledge> catalog = new ArrayList<>();

            for (Pledge pledge : pledges) {
                if (pledge.getStatus() == PledgeStatus.FOR_SALE) {
                    catalog.add(pledge);
                }
            }

            pledges = catalog;
        }

        model.addAttribute("pledges", pledges);
        model.addAttribute("keyword", keyword);
        model.addAttribute("sort", sort);
        model.addAttribute("staff", staff);
        model.addAttribute("admin", admin);

        return "pledges";
    }

    @GetMapping("/add")
    public String add(Model model) {
        model.addAttribute("pledge", new Pledge());

        return "pledge-form";
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("pledge", pledgeService.findById(id));

        return "pledge-form";
    }

    @PostMapping("/save")
    public String save(
            @ModelAttribute("pledge") Pledge pledge,
            BindingResult result,
            @RequestParam(value = "photo", required = false)
            MultipartFile photo,
            Model model) {

        try {
            if (pledge.getId() != null) {
                Pledge oldPledge =
                        pledgeService.findById(pledge.getId());

                pledge.setImageUrl(oldPledge.getImageUrl());
            } else {
                pledge.setImageUrl(null);
            }

            if (result.hasErrors()) {
                throw new IllegalArgumentException(
                        "Проверьте введённые данные");
            }

            pledgeService.validate(pledge);

            if (photo != null && !photo.isEmpty()) {
                pledge.setImageUrl(fileService.save(photo));
            }

            pledgeService.save(pledge);

        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());

            return "pledge-form";
        }

        return "redirect:/pledges";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id) {
        pledgeService.deleteById(id);

        return "redirect:/pledges";
    }
}