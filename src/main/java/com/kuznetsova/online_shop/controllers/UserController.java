package com.kuznetsova.online_shop.controllers;

import com.kuznetsova.online_shop.dto.UserEditDto;
import com.kuznetsova.online_shop.models.User;
import com.kuznetsova.online_shop.repositories.UserRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/users")
public class UserController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping()
    public String getAll(Model model) {
        model.addAttribute("users", userRepository.findAll());
        return "users/index";
    }

    @GetMapping("/{id}")
    public String show(@PathVariable("id") Long id, Model model) {
        model.addAttribute("user", userRepository.findById(id).orElse(null));
        return "users/show";
    }

    @GetMapping("/new")
    public String newUser(@ModelAttribute("user") User user) {
        return "users/new";
    }

    @PostMapping()
    public String create(@ModelAttribute("user") @Valid User user, BindingResult result) {
        if (result.hasErrors()) {
            return "users/new";
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        userRepository.save(user);
        return "redirect:/users";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable("id") Long id, Model model) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return "redirect:/users";
        }
        UserEditDto dto = new UserEditDto(user.getId(), user.getName(), user.getEmail(), "");
        model.addAttribute("user", dto);
        return "users/edit";
    }

    @PatchMapping("/{id}")
    public String update(@PathVariable("id") Long id,
                         @ModelAttribute("user") @Valid UserEditDto userEditDto,
                         BindingResult result) {
        if (userEditDto.getPassword() != null && !userEditDto.getPassword().isBlank()
                && userEditDto.getPassword().length() < 3) {
            result.rejectValue("password", "error.user", "Password should be greater than 3 characters");
        }

        if (result.hasErrors()) {
            userEditDto.setId(id);
            return "users/edit";
        }

        User user = userRepository.findById(id).orElse(null);
        if (user == null) {
            return "redirect:/users";
        }

        user.setName(userEditDto.getName());
        user.setEmail(userEditDto.getEmail());

        if (userEditDto.getPassword() != null && !userEditDto.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(userEditDto.getPassword()));
        }

        userRepository.save(user);
        return "redirect:/users";
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable("id") Long id) {
        userRepository.deleteById(id);
        return "redirect:/users";
    }
}
