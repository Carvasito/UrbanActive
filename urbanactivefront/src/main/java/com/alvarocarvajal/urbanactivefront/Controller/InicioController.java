package com.alvarocarvajal.urbanactivefront.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping
public class InicioController {

    public static final String VISTA_INICIO = "inicio";

    @GetMapping("/inicio")
    public String inicio(Model model) {
        model.addAttribute("currentPage", "inicio");
        return VISTA_INICIO;
    }
}