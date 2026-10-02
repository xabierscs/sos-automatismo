package com.inditex.sos.reports.web;

import com.inditex.sos.reports.domain.ReportType;
import jakarta.validation.constraints.NotNull;

public record StartReportRequest(@NotNull(message = "El tipo de informe es obligatorio") ReportType type) { }
