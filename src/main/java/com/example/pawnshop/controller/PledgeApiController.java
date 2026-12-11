package com.example.pawnshop.controller;

import com.example.pawnshop.model.Pledge;
import com.example.pawnshop.service.PledgeService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pledges")
@SecurityRequirement(name = "basicAuth")
public class PledgeApiController {

    private final PledgeService pledgeService;

    public PledgeApiController(PledgeService pledgeService) {
        this.pledgeService = pledgeService;
    }

    @GetMapping
    public List<Pledge> findAll() {
        return pledgeService.findAll();
    }

    @GetMapping("/{id}")
    public Pledge findById(@PathVariable Long id) {
        return pledgeService.findById(id);
    }
}