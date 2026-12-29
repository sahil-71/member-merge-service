package com.magnoliabay.membermerge.entity;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "care_manager")
public class CareManagerEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String tenantId;
	private String name;

	protected CareManagerEntity() {
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}
}
