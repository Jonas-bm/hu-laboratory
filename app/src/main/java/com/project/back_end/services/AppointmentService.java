
package com.project.back_end.services;

import com.project.back_end.models.Appointment;
import com.project.back_end.models.Doctor;
import com.project.back_end.models.Patient;

import com.project.back_end.DTO.AppointmentDTO;

import com.project.back_end.repositories.AppointmentRepository;
import com.project.back_end.repositories.PatientRepository;
import com.project.back_end.repositories.DoctorRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.HashMap;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
public class AppointmentService {

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private Service service;

    // 1. Book a new appointment
    public int bookAppointment(Appointment appointment) {

        try {
            appointmentRepository.save(appointment);
            return 1;

        } catch (Exception e) {
            return 0;
        }
    }

    // 2. Update an existing appointment
    public ResponseEntity<Map<String, String>> updateAppointment(
            Appointment appointment) {

        Map<String, String> response = new HashMap<>();

        try {

            if (appointment.getId() == null) {
                response.put("message", "Appointment ID is required");

                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(response);
            }

            Optional<Appointment> existingAppointment =
                    appointmentRepository.findById(
                            appointment.getId());

            if (existingAppointment.isEmpty()) {

                response.put("message", "Appointment not found");

                return ResponseEntity
                        .status(HttpStatus.NOT_FOUND)
                        .body(response);
            }

            Appointment existing = existingAppointment.get();

            if (appointment.getDoctor() == null
                    || appointment.getDoctor().getId() == null
                    || appointment.getAppointmentTime() == null
                    || !appointment.getAppointmentTime()
                            .isAfter(LocalDateTime.now())) {

                response.put("message", "Invalid appointment details");

                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(response);
            }

            boolean sameDoctor = existing.getDoctor().getId()
                    .equals(appointment.getDoctor().getId());

            boolean sameTime = existing.getAppointmentTime()
                    .equals(appointment.getAppointmentTime());

            int validation = (sameDoctor && sameTime)
                    ? 1 : service.validateAppointment(appointment);

            if (validation == -1) {

                response.put("message", "Doctor not found");

                return ResponseEntity
                        .status(HttpStatus.NOT_FOUND)
                        .body(response);
            }

            if (validation == 0) {

                response.put("message",
                        "Appointment time is not available");

                return ResponseEntity
                        .status(HttpStatus.CONFLICT)
                        .body(response);
            }

            appointment.setPatient(existing.getPatient());
            appointment.setStatus(existing.getStatus());

            appointmentRepository.save(appointment);

            response.put("message",
                    "Appointment updated successfully");

            return ResponseEntity.ok(response);

        } catch (Exception e) {

            response.put("message",
                    "Some internal error occurred");

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    // 3. Cancel an existing appointment
    public ResponseEntity<Map<String, String>> cancelAppointment(
            long id, String token) {

        Map<String, String> response = new HashMap<>();

        try {

            if (!tokenService.validateToken(token, "patient")) {

                response.put("message", "Invalid or expired token");

                return ResponseEntity
                        .status(HttpStatus.UNAUTHORIZED)
                        .body(response);
            }

            String email = tokenService.extractIdentifier(token);

            Patient patient = patientRepository.findByEmail(email);

            if (patient == null) {

                response.put("message", "Unauthorized");

                return ResponseEntity
                        .status(HttpStatus.UNAUTHORIZED)
                        .body(response);
            }

            Optional<Appointment> optionalAppointment =
                    appointmentRepository.findById(id);

            if (optionalAppointment.isEmpty()) {

                response.put("message", "Appointment not found");

                return ResponseEntity
                        .status(HttpStatus.NOT_FOUND)
                        .body(response);
            }

            Appointment appointment = optionalAppointment.get();

            if (!appointment.getPatient().getId()
                    .equals(patient.getId())) {

                response.put("message",
                        "You are not authorized to cancel this appointment");

                return ResponseEntity
                        .status(HttpStatus.FORBIDDEN)
                        .body(response);
            }

            appointmentRepository.delete(appointment);

            response.put("message",
                    "Appointment cancelled successfully");

            return ResponseEntity.ok(response);

        } catch (Exception e) {

            response.put("message",
                    "Some internal error occurred");

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    // 4. Retrieve appointments for a doctor
    public Map<String, Object> getAppointment(
            String pname, LocalDate date, String token) {

        Map<String, Object> response = new HashMap<>();

        try {

            if (!tokenService.validateToken(token, "doctor")) {
                response.put("message", "Invalid or expired token");
                return response;
            }

            String email = tokenService.extractIdentifier(token);

            Doctor doctor = doctorRepository.findByEmail(email);

            if (doctor == null) {
                response.put("message", "Doctor not found");
                return response;
            }

            if (date == null) {
                response.put("message", "Date is required");
                return response;
            }

            LocalDateTime start = date.atStartOfDay();

            LocalDateTime end = date.plusDays(1)
                    .atStartOfDay()
                    .minusNanos(1);

            List<Appointment> appointments;

            if (pname == null
                    || pname.isBlank()
                    || pname.equalsIgnoreCase("null")
                    || pname.equalsIgnoreCase("all")) {

                appointments = appointmentRepository
                        .findByDoctorIdAndAppointmentTimeBetween(
                                doctor.getId(), start, end);

            } else {

                appointments = appointmentRepository
                        .findByDoctorIdAndPatient_NameContainingIgnoreCaseAndAppointmentTimeBetween(
                                doctor.getId(), pname, start, end);
            }

            List<AppointmentDTO> appointmentDTOs =
                    appointments.stream()
                            .map(this::convertToDTO)
                            .collect(Collectors.toList());

            response.put("appointments", appointmentDTOs);

        } catch (Exception e) {

            response.put("message",
                    "Some internal error occurred");
        }

        return response;
    }

    // Helper method: Convert Appointment to AppointmentDTO
    private AppointmentDTO convertToDTO(
            Appointment appointment) {

        return new AppointmentDTO(
                appointment.getId(),
                appointment.getDoctor().getId(),
                appointment.getDoctor().getName(),
                appointment.getPatient().getId(),
                appointment.getPatient().getName(),
                appointment.getPatient().getEmail(),
                appointment.getPatient().getPhone(),
                appointment.getPatient().getAddress(),
                appointment.getAppointmentTime(),
                appointment.getStatus()
        );
    }
}
