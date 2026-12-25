
package com.project.back_end.services;

import com.project.back_end.models.Doctor;
import com.project.back_end.models.Appointment;
import com.project.back_end.DTO.Login;

import com.project.back_end.repo.DoctorRepository;
import com.project.back_end.repo.AppointmentRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.Objects;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
public class DoctorService {

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private TokenService tokenService;

    // 1. Retrieve doctor availability
    @Transactional(readOnly = true)
    public List<String> getDoctorAvailability(
            Long doctorId, LocalDate date) {

        Optional<Doctor> optionalDoctor =
                doctorRepository.findById(doctorId);

        if (optionalDoctor.isEmpty()) {
            return new ArrayList<>();
        }

        Doctor doctor = optionalDoctor.get();

        LocalDateTime start = date.atStartOfDay();

        LocalDateTime end = date.plusDays(1)
                .atStartOfDay().minusNanos(1);

        List<Appointment> appointments =
                appointmentRepository
                        .findByDoctorIdAndAppointmentTimeBetween(
                                doctorId, start, end);

        List<String> availableSlots = new ArrayList<>();

        if (doctor.getAvailableTimes() == null) {
            return availableSlots;
        }

        for (String slot : doctor.getAvailableTimes()) {

            try {

                String[] times = slot.split("-");

                if (times.length != 2) {
                    continue;
                }

                LocalDateTime slotStart = date.atTime(
                        LocalTime.parse(times[0].trim()));

                LocalDateTime slotEnd = date.atTime(
                        LocalTime.parse(times[1].trim()));

                if (!slotEnd.isAfter(slotStart)) {
                    continue;
                }

                boolean booked = appointments.stream()
                        .anyMatch(appointment ->
                                appointment.getAppointmentTime()
                                        .isBefore(slotEnd)
                                && appointment.getEndTime()
                                        .isAfter(slotStart));

                if (!booked) {
                    availableSlots.add(slot);
                }

            } catch (RuntimeException e) {
                // Ignore invalid time slot formats
            }
        }

        return availableSlots;
    }

    // 2. Save a new doctor
    public int saveDoctor(Doctor doctor) {

        try {

            Doctor existingDoctor =
                    doctorRepository.findByEmail(
                            doctor.getEmail());

            if (existingDoctor != null) {
                return -1;
            }

            doctorRepository.save(doctor);

            return 1;

        } catch (Exception e) {
            return 0;
        }
    }

    // 3. Update doctor details
    public int updateDoctor(Doctor doctor) {

        try {

            Optional<Doctor> optionalDoctor =
                    doctorRepository.findById(doctor.getId());

            if (optionalDoctor.isEmpty()) {
                return -1;
            }

            Doctor existingDoctor = optionalDoctor.get();

            existingDoctor.setName(doctor.getName());
            existingDoctor.setSpecialty(doctor.getSpecialty());
            existingDoctor.setEmail(doctor.getEmail());
            existingDoctor.setPhone(doctor.getPhone());

            existingDoctor.setAvailableTimes(
                    doctor.getAvailableTimes());

            if (doctor.getPassword() != null
                    && !doctor.getPassword().isBlank()) {

                existingDoctor.setPassword(
                        doctor.getPassword());
            }

            doctorRepository.save(existingDoctor);

            return 1;

        } catch (Exception e) {
            return 0;
        }
    }

    // 4. Retrieve all doctors
    public List<Doctor> getDoctors() {

        return doctorRepository.findAll();
    }

    // 5. Delete a doctor
    @Transactional
    public int deleteDoctor(long id) {

        try {

            Optional<Doctor> optionalDoctor =
                    doctorRepository.findById(id);

            if (optionalDoctor.isEmpty()) {
                return -1;
            }

            appointmentRepository.deleteAllByDoctorId(id);

            doctorRepository.delete(optionalDoctor.get());

            doctorRepository.flush();

            return 1;

        } catch (Exception e) {

            TransactionAspectSupport
                    .currentTransactionStatus()
                    .setRollbackOnly();

            return 0;
        }
    }

    // 6. Validate doctor login
    public ResponseEntity<Map<String, String>> validateDoctor(
            Login login) {

        Map<String, String> response = new HashMap<>();

        try {

            if (login == null
                    || login.getIdentifier() == null
                    || login.getPassword() == null) {

                response.put("message", "Invalid credentials");

                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(response);
            }

            Doctor doctor = doctorRepository.findByEmail(
                    login.getIdentifier());

            if (doctor != null
                    && Objects.equals(
                            doctor.getPassword(),
                            login.getPassword())) {

                String token = tokenService.generateToken(
                        doctor.getEmail());

                response.put("token", token);

                return ResponseEntity.ok(response);
            }

            response.put("message", "Invalid credentials");

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(response);

        } catch (Exception e) {

            response.put("message",
                    "Some internal error occurred");

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    // 7. Find doctors by name
    public Map<String, Object> findDoctorByName(String name) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors =
                doctorRepository.findByNameLike(name);

        response.put("doctors", doctors);

        return response;
    }

    // 8. Filter doctors by name, specialty and time
    public Map<String, Object> filterDoctorsByNameSpecilityandTime(
            String name, String specialty, String amOrPm) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors = doctorRepository
                .findByNameContainingIgnoreCaseAndSpecialtyIgnoreCase(
                        name, specialty);

        response.put("doctors",
                filterDoctorByTime(doctors, amOrPm));

        return response;
    }

    // 9. Filter doctors by name and time
    public Map<String, Object> filterDoctorByNameAndTime(
            String name, String amOrPm) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors =
                doctorRepository.findByNameLike(name);

        response.put("doctors",
                filterDoctorByTime(doctors, amOrPm));

        return response;
    }

    // 10. Filter doctors by name and specialty
    public Map<String, Object> filterDoctorByNameAndSpecility(
            String name, String specilty) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors = doctorRepository
                .findByNameContainingIgnoreCaseAndSpecialtyIgnoreCase(
                        name, specilty);

        response.put("doctors", doctors);

        return response;
    }

    // 11. Filter doctors by specialty and time
    public Map<String, Object> filterDoctorByTimeAndSpecility(
            String specilty, String amOrPm) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors =
                doctorRepository.findBySpecialtyIgnoreCase(
                        specilty);

        response.put("doctors",
                filterDoctorByTime(doctors, amOrPm));

        return response;
    }

    // 12. Filter doctors by specialty
    public Map<String, Object> filterDoctorBySpecility(
            String specilty) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors =
                doctorRepository.findBySpecialtyIgnoreCase(
                        specilty);

        response.put("doctors", doctors);

        return response;
    }

    // 13. Filter all doctors by time
    public Map<String, Object> filterDoctorsByTime(
            String amOrPm) {

        Map<String, Object> response = new HashMap<>();

        List<Doctor> doctors = doctorRepository.findAll();

        response.put("doctors",
                filterDoctorByTime(doctors, amOrPm));

        return response;
    }

    // Private helper method for AM/PM filtering
    private List<Doctor> filterDoctorByTime(
            List<Doctor> doctors, String amOrPm) {

        if (amOrPm == null
                || (!amOrPm.equalsIgnoreCase("AM")
                && !amOrPm.equalsIgnoreCase("PM"))) {

            return doctors;
        }

        return doctors.stream()
                .filter(doctor -> {

                    if (doctor.getAvailableTimes() == null) {
                        return false;
                    }

                    return doctor.getAvailableTimes()
                            .stream()
                            .anyMatch(slot -> {

                                try {

                                    String[] times =
                                            slot.split("-");

                                    LocalTime startTime =
                                            LocalTime.parse(
                                                    times[0].trim());

                                    if (amOrPm.equalsIgnoreCase("AM")) {
                                        return startTime.isBefore(
                                                LocalTime.NOON);
                                    }

                                    return !startTime.isBefore(
                                            LocalTime.NOON);

                                } catch (RuntimeException e) {
                                    return false;
                                }
                            });
                })
                .collect(Collectors.toList());
    }
}
