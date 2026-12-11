package com.juanvasco.cleancash.service.statement;

/** Reads the movements of a bank statement PDF (implemented with the Claude API). */
public interface StatementParser {

    StatementResult parse(byte[] pdf);
}
