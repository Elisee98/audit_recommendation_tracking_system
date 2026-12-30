package com.rra.audit.model;

/** The ten RRA roles. Kept in sync with auth-service's identity enum. */
public enum Role {
    INTERNAL_AUDITOR,
    QMS_AUDITOR,
    DIRECTOR_IA,
    TEAM_LEADER_QMS,
    DEPARTMENTAL_STAFF,
    DIRECTOR,
    ASSISTANT_COMMISSIONER,
    COMMISSIONER,
    COMMISSIONER_GENERAL,
    ADMIN
}