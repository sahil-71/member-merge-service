package com.magnoliabay.membermerge.entity;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "claim")
public class ClaimEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String tenantId;
	private String memberKey;
	private String code;
	private LocalDate serviceDate;
	private LocalDate receivedDate;
	private String note;

	protected ClaimEntity() {
	}
}
