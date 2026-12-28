package com.basketballsim.web;

import com.basketballsim.domain.Guild;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.GuildRepository;
import com.basketballsim.repo.TeamRepository;
import com.basketballsim.service.GuildService;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/guilds")
public class GuildController {

    private final GuildRepository guilds;
    private final TeamRepository teams;
    private final GuildService service;

    public GuildController(GuildRepository guilds, TeamRepository teams, GuildService service) {
        this.guilds = guilds;
        this.teams = teams;
        this.service = service;
    }

    @GetMapping
    public String index(Model model) {
        Map<Long, List<Team>> members = new HashMap<>();
        for (Team t : teams.findAllByDeletedAtIsNullOrderByNameAsc()) {
            for (Guild g : t.getGuilds()) {
                members.computeIfAbsent(g.getId(), k -> new ArrayList<>()).add(t);
            }
        }
        model.addAttribute("guilds", guilds.findAllByOrderByNameAsc());
        model.addAttribute("members", members);
        return "guilds/index";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("guild", new GuildInput());
        return formView(model, null);
    }

    @PostMapping
    public String store(@Valid @ModelAttribute("guild") GuildInput input, BindingResult errors,
                        Model model, RedirectAttributes flash) {
        if (input.getName() != null && guilds.existsByNameIgnoreCase(input.getName().trim())) {
            errors.rejectValue("name", "duplicate", "A guild with this name already exists");
        }
        if (errors.hasErrors()) {
            return formView(model, null);
        }
        Guild guild = new Guild();
        input.applyTo(guild);
        service.save(guild, input.getTeamIds());
        flash.addFlashAttribute("message", "Guild created.");
        return "redirect:/guilds";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        Guild guild = guilds.findById(id).orElseThrow(() -> new NotFound("Guild " + id));
        List<Team> members = teams.findAllByDeletedAtIsNullOrderByNameAsc().stream()
                .filter(t -> t.isInGuild(id)).toList();
        model.addAttribute("guild", GuildInput.from(guild, members));
        return formView(model, id);
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("guild") GuildInput input,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        Guild guild = guilds.findById(id).orElseThrow(() -> new NotFound("Guild " + id));
        if (input.getName() != null && guilds.existsByNameIgnoreCaseAndIdNot(input.getName().trim(), id)) {
            errors.rejectValue("name", "duplicate", "A guild with this name already exists");
        }
        if (errors.hasErrors()) {
            return formView(model, id);
        }
        input.applyTo(guild);
        service.save(guild, input.getTeamIds());
        flash.addFlashAttribute("message", "Guild updated.");
        return "redirect:/guilds";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        service.delete(id);
        flash.addFlashAttribute("message", "Guild deleted; its teams are kept.");
        return "redirect:/guilds";
    }

    private String formView(Model model, Long id) {
        model.addAttribute("guildId", id);
        model.addAttribute("allTeams", teams.findAllByDeletedAtIsNullOrderByNameAsc());
        return "guilds/form";
    }
}
