package com.medibook.dossierspatients.services;

import com.medibook.dossierspatients.dto.ConsultationRequestDto;
import com.medibook.dossierspatients.dto.ConsultationResponseDto;

import java.util.List;

public interface ConsultationService {

    ConsultationResponseDto addConsultation(Long dossierId, ConsultationRequestDto request);

    List<ConsultationResponseDto> getConsultationsByDossierId(Long dossierId);

    ConsultationResponseDto getConsultationById(Long id);

    ConsultationResponseDto updateConsultation(Long id, ConsultationRequestDto request);

    void deleteConsultation(Long id);
}
