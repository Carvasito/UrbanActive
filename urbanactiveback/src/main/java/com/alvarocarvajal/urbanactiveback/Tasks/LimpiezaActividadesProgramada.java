package com.alvarocarvajal.urbanactiveback.Tasks;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.Pago;
import com.alvarocarvajal.urbanactiveback.Model.Reserva;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ChatMensajeRepository;
import com.alvarocarvajal.urbanactiveback.Repository.PagoRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ReservaRepository;

import jakarta.transaction.Transactional;

@Component
public class LimpiezaActividadesProgramada {

    private static final Logger log = LoggerFactory.getLogger(LimpiezaActividadesProgramada.class);

    private final ActividadRepository actividadRepository;
    private final ReservaRepository reservaRepository;
    private final PagoRepository pagoRepository;
    private final ChatMensajeRepository chatMensajeRepository;

    public LimpiezaActividadesProgramada(
            ActividadRepository actividadRepository,
            ReservaRepository reservaRepository,
            PagoRepository pagoRepository,
            ChatMensajeRepository chatMensajeRepository) {
        this.actividadRepository = actividadRepository;
        this.reservaRepository = reservaRepository;
        this.pagoRepository = pagoRepository;
        this.chatMensajeRepository = chatMensajeRepository;
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void borrarActividadesPasadasConMasDeUnaSemana() {
        LocalDateTime limite = LocalDateTime.now().minusDays(7);
        List<Actividad> actividadesAntiguas = actividadRepository.findByFechaBefore(limite);

        if (actividadesAntiguas == null || actividadesAntiguas.isEmpty()) {
            return;
        }

        for (Actividad actividad : actividadesAntiguas) {
            if (actividad == null || actividad.getId() == null) {
                continue;
            }

            log.info("Eliminando actividad pasada con más de una semana. ID={}", actividad.getId());

            List<Reserva> reservas = reservaRepository.findByActividadId(actividad.getId());
            Set<Pago> pagosAsociados = new LinkedHashSet<>();

            if (reservas != null && !reservas.isEmpty()) {
                for (Reserva reserva : reservas) {
                    if (reserva.getPago() != null) {
                        Pago pago = reserva.getPago();
                        pago.setReserva(null);
                        pagoRepository.save(pago);
                        pagosAsociados.add(pago);
                    }
                    reserva.setPago(null);
                }

                reservaRepository.saveAll(reservas);
                reservaRepository.deleteAll(reservas);
            }

            if (!pagosAsociados.isEmpty()) {
                pagoRepository.deleteAll(pagosAsociados);
            }

            chatMensajeRepository.deleteByActividadId(actividad.getId());
            actividadRepository.delete(actividad);
        }
    }
}