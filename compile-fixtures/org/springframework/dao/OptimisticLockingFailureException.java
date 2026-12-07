package org.springframework.dao; public class OptimisticLockingFailureException extends RuntimeException { public OptimisticLockingFailureException(String message){super(message);} }
