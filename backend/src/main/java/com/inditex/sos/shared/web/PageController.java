package com.inditex.sos.shared.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
    @GetMapping("/")
    public String home() {
        return "redirect:/home";
    }

    @GetMapping("/home")
    public String homePage() {
        return "forward:/index.html";
    }

    @GetMapping("/status")
    public String status() {
        return "forward:/index.html";
    }

    @GetMapping("/revivir-pedido")
    public String reviveOrder() {
        return "forward:/index.html";
    }

    @GetMapping("/tareas-operativas/crear-tareas-diarias")
    public String createDailyTasks() {
        return "forward:/index.html";
    }

    @GetMapping("/tareas-operativas/cancelar-donaciones")
    public String cancelDonations() { return "forward:/index.html"; }

    @GetMapping("/descuadre-grids")
    public String gridMismatch() {
        return "forward:/index.html";
    }

    @GetMapping("/system/logs")
    public String logs() {
        return "forward:/index.html";
    }

    @GetMapping("/stores-merchants")
    public String storesMerchants() {
        return "forward:/index.html";
    }

    @GetMapping("/cuadres/resell-informes")
    public String resellReports() {
        return "forward:/index.html";
    }

    @GetMapping("/cuadres/cuadre-postventa")
    public String postSalesReconciliation() {
        return "forward:/index.html";
    }

    @GetMapping("/cuadres/cuadre-tec-pedidos")
    public String cuadreTecOrders() { return "forward:/index.html"; }
}
