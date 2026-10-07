package com.rra.auth.model;
import java.time.LocalDateTime;
import jakarta.persistence.*;
@Entity @Table(name="ia_authority_delegations")
public class IaAuthorityDelegation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="delegate_email",nullable=false) private String delegateEmail;
 @Column(nullable=false) private String authority;
 @Column(name="granted_by",nullable=false) private String grantedBy;
 @Column(name="granted_at",nullable=false) private LocalDateTime grantedAt;
 @Column(nullable=false) private boolean active=true;
 @Column(name="valid_until") private LocalDateTime validUntil;
 @PrePersist void created(){if(grantedAt==null)grantedAt=LocalDateTime.now();}
 public Long getId(){return id;} public String getDelegateEmail(){return delegateEmail;} public void setDelegateEmail(String v){delegateEmail=v;}
 public String getAuthority(){return authority;} public void setAuthority(String v){authority=v;} public String getGrantedBy(){return grantedBy;} public void setGrantedBy(String v){grantedBy=v;}
 public LocalDateTime getGrantedAt(){return grantedAt;} public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
 public LocalDateTime getValidUntil(){return validUntil;} public void setValidUntil(LocalDateTime v){validUntil=v;}
}
