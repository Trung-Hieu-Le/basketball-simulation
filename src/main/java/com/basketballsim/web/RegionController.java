package com.basketballsim.web;

import com.basketballsim.domain.Region;
import com.basketballsim.repo.RegionRepository;
import jakarta.validation.Valid;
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
@RequestMapping("/regions")
public class RegionController {

    private final RegionRepository regions;

    public RegionController(RegionRepository regions) {
        this.regions = regions;
    }

    @GetMapping
    public String index(Model model) {
        model.addAttribute("regions", regions.findAllByOrderByNameAsc());
        return "regions/index";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("region", new RegionInput());
        model.addAttribute("regionId", null);
        return "regions/form";
    }

    @PostMapping
    public String store(@Valid @ModelAttribute("region") RegionInput input, BindingResult errors,
                        Model model, RedirectAttributes flash) {
        if (input.getName() != null && regions.existsByNameIgnoreCase(input.getName().trim())) {
            errors.rejectValue("name", "duplicate", "A region with this name already exists");
        }
        if (errors.hasErrors()) {
            model.addAttribute("regionId", null);
            return "regions/form";
        }
        Region region = new Region();
        input.applyTo(region);
        regions.save(region);
        flash.addFlashAttribute("message", "Region created.");
        return "redirect:/regions";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        Region region = regions.findById(id).orElseThrow(() -> new NotFound("Region " + id));
        model.addAttribute("region", RegionInput.from(region));
        model.addAttribute("regionId", id);
        return "regions/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("region") RegionInput input,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        Region region = regions.findById(id).orElseThrow(() -> new NotFound("Region " + id));
        if (input.getName() != null && regions.existsByNameIgnoreCaseAndIdNot(input.getName().trim(), id)) {
            errors.rejectValue("name", "duplicate", "A region with this name already exists");
        }
        if (errors.hasErrors()) {
            model.addAttribute("regionId", id);
            return "regions/form";
        }
        input.applyTo(region);
        regions.save(region);
        flash.addFlashAttribute("message", "Region updated.");
        return "redirect:/regions";
    }

    /** Teams of a deleted region keep existing with no region (FK is ON DELETE SET NULL). */
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        regions.deleteById(id);
        flash.addFlashAttribute("message", "Region deleted.");
        return "redirect:/regions";
    }
}
