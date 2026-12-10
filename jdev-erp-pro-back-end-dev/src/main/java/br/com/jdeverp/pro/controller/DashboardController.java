package br.com.jdeverp.pro.controller;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.jdeverp.pro.dto.DashboardDTO;
import br.com.jdeverp.pro.enums.StatusPedido;
import br.com.jdeverp.pro.service.DashboardService;

@PreAuthorize("isAuthenticated()")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

	@Autowired
	private DashboardService dashboardService;

	/*Resumo do painel. Período (yyyy-MM-dd) e status são opcionais.*/
	@GetMapping("/resumo")
	public ResponseEntity<DashboardDTO> resumo(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
			@RequestParam(required = false) StatusPedido status) {
		return ResponseEntity.ok(dashboardService.resumo(dataInicio, dataFim, status));
	}
}
