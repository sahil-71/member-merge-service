package com.magnoliabay.membermerge.exception;

/** The request as a whole cannot be processed. The message is returned to the caller, so it holds no member data. */
public class BadRequestException extends RuntimeException {

	public BadRequestException(String message) {
		super(message);
	}
}
