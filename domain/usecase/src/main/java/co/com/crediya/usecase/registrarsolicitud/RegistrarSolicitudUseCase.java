package co.com.crediya.usecase.registrarsolicitud;

import co.com.crediya.model.solicitud.EstadoSolicitud;
import co.com.crediya.model.solicitud.Solicitud;
import co.com.crediya.model.solicitud.exception.BusinessException;
import co.com.crediya.model.solicitud.exception.ErrorCode;
import co.com.crediya.model.solicitud.gateways.SolicitudRepository;
import co.com.crediya.model.tipoprestamo.TipoPrestamo;
import co.com.crediya.model.tipoprestamo.gateways.TipoPrestamoRepository;
import co.com.crediya.model.usuario.AuthenticatedUser;
import co.com.crediya.model.usuario.UsuarioInfo;
import co.com.crediya.model.user.Role;
import co.com.crediya.model.usuario.gateways.UsuarioGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.java.Log;

import java.util.Objects;

@Log
@RequiredArgsConstructor
public class RegistrarSolicitudUseCase {

    private static final EstadoSolicitud ESTADO_INICIAL = EstadoSolicitud.PENDIENTE_REVISION;

    private final SolicitudRepository solicitudRepository;
    private final TipoPrestamoRepository tipoPrestamoRepository;
    private final UsuarioGateway usuarioGateway;

    public Solicitud registrar(Solicitud solicitud, AuthenticatedUser authenticatedUser) {
        Objects.requireNonNull(solicitud, "La solicitud no puede ser nula");
        log.info("Iniciando registro de solicitud de préstamo");
        validateSolicitud(solicitud);
        if (authenticatedUser == null || authenticatedUser.rol() != Role.CLIENTE
                || !solicitud.getDocumentoIdentidad().equals(authenticatedUser.documentoIdentidad())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        TipoPrestamo tipoPrestamo = obtenerTipoPrestamo(solicitud.getTipoPrestamo().getNombre());

        Solicitud nueva = solicitud.toBuilder()
                .tipoPrestamo(tipoPrestamo)
                .estado(ESTADO_INICIAL)
                .build();
        enriquecerConUsuario(nueva, authenticatedUser);

        Solicitud guardada = solicitudRepository.save(nueva);
        log.log(java.util.logging.Level.INFO, "Solicitud registrada con id {0}", guardada.getId());
        return guardada;
    }

    private void validateSolicitud(Solicitud solicitud) {
        if (solicitud.getTipoPrestamo() == null || solicitud.getTipoPrestamo().getNombre() == null
                || solicitud.getTipoPrestamo().getNombre().isBlank()) {
            throw new BusinessException(ErrorCode.REQUIRED_FIELD_EMPTY, "tipo_prestamo");
        }
        if (solicitud.getDocumentoIdentidad() == null || solicitud.getDocumentoIdentidad().isBlank()) {
            throw new BusinessException(ErrorCode.REQUIRED_FIELD_EMPTY, "documento_identidad");
        }
        if (solicitud.getMonto() == null || solicitud.getMonto().compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.AMOUNT_TOO_LOW);
        }
        if (solicitud.getPlazo() == null || solicitud.getPlazo() <= 0) {
            throw new BusinessException(ErrorCode.PLAZO_INVALID);
        }
    }

    private void enriquecerConUsuario(Solicitud solicitud, AuthenticatedUser authenticatedUser) {
        UsuarioInfo info = usuarioGateway.obtenerPorDocumento(solicitud.getDocumentoIdentidad(), authenticatedUser.token())
                .orElseThrow(() -> new BusinessException(ErrorCode.CLIENTE_NO_ENCONTRADO));
        if (!authenticatedUser.correoElectronico().equalsIgnoreCase(info.correoElectronico())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (info.correoElectronico() == null || info.nombre() == null || info.nombre().isBlank() || info.salarioBase() == null) {
            throw new BusinessException(ErrorCode.CLIENTE_INCOMPLETO);
        }
        solicitud.setEmail(info.correoElectronico());
        solicitud.setNombre(info.nombre());
        solicitud.setSalarioBase(info.salarioBase());
    }

    private TipoPrestamo obtenerTipoPrestamo(String nombre) {
        return tipoPrestamoRepository.findByNombre(nombre)
                .orElseThrow(() -> {
                    log.warning("Tipo de préstamo inexistente en la solicitud");
                    return new BusinessException(ErrorCode.TIPO_PRESTAMO_NO_ENCONTRADO);
                });
    }
}
