package co.com.crediya.model.solicitud.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {

    ACCESS_DENIED("El cliente solo puede registrar solicitudes para sí mismo"),
    CLIENTE_NO_ENCONTRADO("El cliente no existe"),
    CLIENTE_INCOMPLETO("El cliente no tiene la información necesaria para la solicitud"),
    ESTADO_FUERA_DE_REVISION("El estado no pertenece a la bandeja de revisión"),
    PAGINACION_INVALIDA("La página debe ser >= 0 y el tamaño estar entre 1 y 50"),
    TIPO_PRESTAMO_NO_ENCONTRADO("El tipo de préstamo indicado no existe"),
    REQUIRED_FIELD_EMPTY("El campo %s es obligatorio"),
    AMOUNT_TOO_LOW("El campo monto debe ser mayor que cero"),
    PLAZO_INVALID("El campo plazo debe ser mayor que cero");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }
}