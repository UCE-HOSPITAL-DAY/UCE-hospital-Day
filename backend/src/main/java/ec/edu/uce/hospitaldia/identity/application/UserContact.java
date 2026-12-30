package ec.edu.uce.hospitaldia.identity.application;

/** Name and email of a user, for the administrator to contact a patient (BR-14). */
public record UserContact(String fullName, String email) {}
