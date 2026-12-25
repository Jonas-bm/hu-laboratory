
# Smart Clinic Management System - Database Schema Design

## Overview

The Smart Clinic Management System uses MySQL and MongoDB to store
and manage clinical and operational data.

MySQL stores structured data that requires relationships, constraints,
and transactional consistency.

MongoDB stores flexible documents such as prescriptions, feedback,
activity logs, and messages.

## MySQL Database Design

### Table: patients

- id: INT, Primary Key, Auto Increment
- name: VARCHAR(100), Not Null
- email: VARCHAR(150), Not Null, Unique
- password: VARCHAR(255), Not Null
- phone: VARCHAR(20), Not Null
- address: VARCHAR(255)
- date_of_birth: DATE
- active: BOOLEAN, Default TRUE
- created_at: DATETIME, Default CURRENT_TIMESTAMP

**Design Notes:**
- Each patient must have a unique email address.
- Passwords must be securely hashed.
- Email and phone formats must be validated by the application.
- Inactive patients are retained to preserve appointment history.

### Table: doctors

- id: INT, Primary Key, Auto Increment
- name: VARCHAR(100), Not Null
- email: VARCHAR(150), Not Null, Unique
- password: VARCHAR(255), Not Null
- specialty: VARCHAR(100), Not Null
- phone: VARCHAR(20), Not Null
- active: BOOLEAN, Default TRUE
- created_at: DATETIME, Default CURRENT_TIMESTAMP
- updated_at: DATETIME

**Design Notes:**
- Each doctor must have a unique email address.
- Doctors can update their specialty and contact information.
- Only active doctors are displayed as available in the public portal.
- Doctor profiles can be deactivated without deleting medical records.

### Table: appointments

- id: INT, Primary Key, Auto Increment
- doctor_id: INT, Not Null, Foreign Key -> doctors(id)
- patient_id: INT, Not Null, Foreign Key -> patients(id)
- appointment_time: DATETIME, Not Null
- duration_minutes: INT, Not Null, Default 60
- status: INT, Not Null, Default 0
- reason: VARCHAR(255)
- created_at: DATETIME, Default CURRENT_TIMESTAMP

**Status Values:**
- 0 = Scheduled
- 1 = Completed
- 2 = Cancelled

**Constraints:**
- CHECK (duration_minutes = 60)
- CHECK (status IN (0, 1, 2))
- ON DELETE RESTRICT for doctor_id
- ON DELETE RESTRICT for patient_id

**Design Notes:**
- Each appointment has a duration of one hour.
- A doctor cannot have overlapping active appointments.
- Appointment availability must be validated before booking.
- Booking validation must use transactions to prevent double bookings.
- Previous appointments are retained for historical purposes.
- Cancelled appointments remain in the database.
- Monthly appointment statistics can be obtained using a MySQL
  stored procedure.

### Table: admin

- id: INT, Primary Key, Auto Increment
- username: VARCHAR(50), Not Null, Unique
- password: VARCHAR(255), Not Null
- name: VARCHAR(100), Not Null
- email: VARCHAR(150), Not Null, Unique
- active: BOOLEAN, Default TRUE
- created_at: DATETIME, Default CURRENT_TIMESTAMP

**Design Notes:**
- Administrators authenticate using a username and password.
- Passwords must be securely hashed.
- Only authorized administrators can manage doctor profiles.
- Database operations must follow role-based access control.

### Table: doctor_availability

- id: INT, Primary Key, Auto Increment
- doctor_id: INT, Not Null, Foreign Key -> doctors(id)
- start_time: DATETIME, Not Null
- end_time: DATETIME, Not Null
- is_available: BOOLEAN, Not Null, Default TRUE
- created_at: DATETIME, Default CURRENT_TIMESTAMP

**Constraints:**
- CHECK (end_time > start_time)
- ON DELETE RESTRICT for doctor_id

**Design Notes:**
- Each doctor can manage their own availability.
- Unavailable periods must not be offered to patients.
- Availability records must be checked before booking appointments.
- Conflicts with confirmed appointments must be handled explicitly.

### Database Relationships

- One patient can have many appointments (1:N).
- One doctor can have many appointments (1:N).
- One doctor can have many availability records (1:N).
- Each appointment belongs to one patient and one doctor.
- Administrators manage doctor profiles through authorized
  application operations.

### Data Integrity and Security

- Primary keys uniquely identify each record.
- Foreign keys maintain referential integrity.
- Unique constraints prevent duplicate accounts.
- Required fields use NOT NULL constraints.
- Passwords are stored as secure hashes.
- Sensitive medical information is restricted to authorized users.
- Historical appointment records are preserved.
- Indexes should be created for doctor_id, patient_id,
  and appointment_time to improve query performance.

### Monthly Appointment Statistics

A MySQL stored procedure will retrieve the number of appointments
grouped by year and month.

The procedure will return:

- Year
- Month
- Total appointments

This functionality allows administrators to monitor clinic usage
without modifying appointment records.

## MongoDB Collection Design

### Collection: prescriptions

Stores medical prescriptions associated with appointments.

```json
{
  "_id": {
    "$oid": "64abc1234567890123456789"
  },
  "appointmentId": 51,
  "patientId": 101,
  "doctorId": 12,
  "patientName": "John Smith",
  "medications": [
    {
      "name": "Example medication",
      "dosage": "As prescribed",
      "frequency": "As prescribed",
      "duration": "As prescribed"
    }
  ],
  "doctorNotes": "Example prescription for schema demonstration.",
  "refillCount": 0,
  "pharmacy": {
    "name": "Central Pharmacy",
    "location": "Main Street"
  },
  "tags": [
    "general-consultation",
    "prescription"
  ],
  "metadata": {
    "createdAt": {
      "$date": "2026-12-25T10:00:00Z"
    },
    "updatedAt": {
      "$date": "2026-12-25T10:00:00Z"
    },
    "schemaVersion": 1
  }
}
```

**Design Notes:**
- Prescriptions reference MySQL appointments, patients, and doctors.
- Multiple medications can be stored in an embedded array.
- Each prescription is associated with a specific appointment.
- Only authorized doctors can create or update prescriptions.
- Patient IDs are used to avoid duplicating complete patient records.
- Patient names may be retained as historical snapshots.

### Collection: feedback

Stores optional feedback submitted by patients.

```json
{
  "_id": {
    "$oid": "64abc1234567890123456790"
  },
  "patientId": 101,
  "doctorId": 12,
  "appointmentId": 51,
  "rating": 5,
  "comment": "Excellent medical service.",
  "categories": {
    "communication": 5,
    "punctuality": 4,
    "professionalism": 5
  },
  "tags": [
    "positive",
    "consultation"
  ],
  "createdAt": {
    "$date": "2026-12-25T12:00:00Z"
  },
  "schemaVersion": 1
}
```

**Design Notes:**
- Feedback is optional.
- Ratings must be between 1 and 5.
- Additional feedback categories can be introduced when needed.
- Patients can submit feedback for their completed appointments.

### Collection: logs

Stores application activity and audit events.

```json
{
  "_id": {
    "$oid": "64abc1234567890123456791"
  },
  "userId": 1,
  "userRole": "admin",
  "action": "ADD_DOCTOR",
  "description": "A new doctor profile was created.",
  "metadata": {
    "doctorId": 12,
    "status": "success",
    "source": "admin-portal"
  },
  "timestamp": {
    "$date": "2026-12-25T09:00:00Z"
  },
  "schemaVersion": 1
}
```

**Design Notes:**
- Logs support auditing and activity monitoring.
- Logs can record login, logout, registration, and booking events.
- Passwords, authentication tokens, and sensitive medical details
  must not be stored in logs.
- Audit records must have restricted access.

### Collection: messages

Stores communication between patients and doctors.

```json
{
  "_id": {
    "$oid": "64abc1234567890123456792"
  },
  "conversationId": "CONV-001",
  "appointmentId": 51,
  "sender": {
    "userId": 101,
    "role": "patient"
  },
  "receiver": {
    "userId": 12,
    "role": "doctor"
  },
  "message": "I would like to confirm my upcoming appointment.",
  "attachments": [],
  "isRead": false,
  "sentAt": {
    "$date": "2026-12-25T11:00:00Z"
  },
  "schemaVersion": 1
}
```

**Design Notes:**
- Messages reference users stored in MySQL.
- Attachments can be included as metadata and secure file references.
- Only conversation participants and explicitly authorized personnel
  can access messages.
- Messages are an optional feature for future implementation.

### MongoDB Data Integrity and Security

- MongoDB generates a unique ObjectId for each document.
- MySQL identifiers are used to reference relational records.
- Cross-database references must be validated by the application.
- JSON Schema validation can enforce required document fields.
- Indexes should be created for frequently queried fields such as
  appointmentId, patientId, doctorId, and conversationId.
- Sensitive clinical documents require role-based access control.
- The schemaVersion field supports future schema evolution.

## Database Design Justification

### Why MySQL?

MySQL is used for structured and transactional data, including:

- Patient registration
- Doctor registration
- Administrator authentication
- Appointment scheduling
- Doctor availability
- Monthly appointment statistics

These operations require data integrity, relationships,
constraints, and transactional consistency.

### Why MongoDB?

MongoDB is used for flexible document-oriented data, including:

- Medical prescriptions
- Patient feedback
- Application activity logs
- Messages and attachment metadata

These documents may contain nested objects, arrays,
and optional fields that can evolve over time.

## Conclusion

The proposed hybrid database architecture combines the reliability
of MySQL with the flexibility of MongoDB.

This design supports the administrator, patient, and doctor user
stories of the Smart Clinic Management System and provides a
foundation for future Java, JPA, and MongoDB implementation.
