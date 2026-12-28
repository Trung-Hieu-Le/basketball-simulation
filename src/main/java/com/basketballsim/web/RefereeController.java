package com.basketballsim.web;

import com.basketballsim.domain.Referee;
import com.basketballsim.repo.RefereeRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/referees")
public class RefereeController {

    private final RefereeRepository referees;

    public RefereeController(RefereeRepository referees) {
        this.referees = referees;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("referees", referees.findAllByOrderByNameAsc());
        return "referees/index";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("referee", new RefereeInput());
        model.addAttribute("refereeId", null);
        return "referees/form";
    }

    @PostMapping
    public String store(@Valid @ModelAttribute("referee") RefereeInput input, BindingResult errors,
                        Model model, RedirectAttributes flash) {
        if (input.getName() != null && referees.existsByNameIgnoreCase(input.getName().trim())) {
            errors.rejectValue("name", "duplicate", "A referee with this name already exists");
        }
        if (errors.hasErrors()) {
            model.addAttribute("refereeId", null);
            return "referees/form";
        }
        Referee referee = new Referee();
        input.applyTo(referee);
        referees.save(referee);
        flash.addFlashAttribute("message", "Referee created.");
        return "redirect:/referees";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        Referee referee = referees.findById(id).orElseThrow(() -> new NotFound("Referee " + id));
        model.addAttribute("referee", RefereeInput.from(referee));
        model.addAttribute("refereeId", id);
        return "referees/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("referee") RefereeInput input,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        Referee referee = referees.findById(id).orElseThrow(() -> new NotFound("Referee " + id));
        if (input.getName() != null && referees.existsByNameIgnoreCaseAndIdNot(input.getName().trim(), id)) {
            errors.rejectValue("name", "duplicate", "A referee with this name already exists");
        }
        if (errors.hasErrors()) {
            model.addAttribute("refereeId", id);
            return "referees/form";
        }
        input.applyTo(referee);
        referees.save(referee);
        flash.addFlashAttribute("message", "Referee updated.");
        return "redirect:/referees";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        try {
            referees.deleteById(id);
            flash.addFlashAttribute("message", "Referee deleted.");
        } catch (DataIntegrityViolationException e) {
            flash.addFlashAttribute("error", "This referee is assigned to season games and cannot be deleted.");
        }
        return "redirect:/referees";
    }
}
