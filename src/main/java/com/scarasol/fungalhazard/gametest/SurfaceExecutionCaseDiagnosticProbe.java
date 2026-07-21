package com.scarasol.fungalhazard.gametest;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

final class SurfaceExecutionCaseDiagnosticProbe {

    private SurfaceExecutionCaseDiagnosticProbe() {
    }

    static <P, D> Result<P, D> run(Supplier<P> productionOperation,
                                    Supplier<D> diagnosticOperation) {
        return run(productionOperation, ignored -> diagnosticOperation.get());
    }

    static <P, D> Result<P, D> run(Supplier<P> productionOperation,
                                    Function<P, D> diagnosticOperation) {
        Objects.requireNonNull(productionOperation, "productionOperation");
        Objects.requireNonNull(diagnosticOperation, "diagnosticOperation");

        long productionStart = System.nanoTime();
        P productionResult = productionOperation.get();
        long productionNanos = System.nanoTime() - productionStart;

        long diagnosticStart = System.nanoTime();
        D diagnosticResult = diagnosticOperation.apply(productionResult);
        long diagnosticNanos = System.nanoTime() - diagnosticStart;

        return new Result<>(productionResult, diagnosticResult, productionNanos, diagnosticNanos);
    }

    record Result<P, D>(P productionResult,
                        D diagnosticResult,
                        long productionNanos,
                        long diagnosticNanos) {
    }
}
