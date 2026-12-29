package com.magnoliabay.membermerge.exception;

/** The request contradicts something already saved. */
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}
}
