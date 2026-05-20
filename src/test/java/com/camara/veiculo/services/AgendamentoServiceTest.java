package com.camara.veiculo.services;


import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.camara.veiculo.dto.request.AgendamentoRequestDTO;
import com.camara.veiculo.entity.Agendamento;
import com.camara.veiculo.entity.Veiculo;
import com.camara.veiculo.enums.StatusAgendamento;
import com.camara.veiculo.exception.ConflictException;
import com.camara.veiculo.exception.ResourceNotFoundException;
import com.camara.veiculo.repository.AgendamentoRepository;
import com.camara.veiculo.repository.FormularioRepository;
import com.camara.veiculo.repository.VeiculoRepository;
import com.camara.veiculo.service.AgendamentoService;

@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {

    @Mock AgendamentoRepository agendamentoRepository;
    @Mock VeiculoRepository veiculoRepository;
    @Mock FormularioRepository formularioRepository;
    @InjectMocks AgendamentoService agendamentoService;

    private final LocalDateTime inicio = LocalDateTime.now().plusDays(2);
    private final LocalDateTime fim = LocalDateTime.now().plusDays(2).plusHours(8);

    private AgendamentoRequestDTO buildDTO(Long veiculoId) {
        return new AgendamentoRequestDTO(
            "Maria Santos", "Assessora", veiculoId, inicio, fim
        );
    }

    @Test
    void deveLancarConflictQuandoHaConflitosAgendamento() {
        Veiculo ativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(true).build();
        when(veiculoRepository.findById(1L)).thenReturn(Optional.of(ativo));
        when(agendamentoRepository.findConflitosAtivos(any(), any(), any()))
            .thenReturn(List.of(new Agendamento()));

        assertThatThrownBy(() -> agendamentoService.criar(buildDTO(1L)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("agendamento");
    }

    @Test
    void deveLancarNotFoundAoCancelarAgendamentoInexistente() {
        when(agendamentoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> agendamentoService.cancelar(99L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("99");
    }

    @Test
    void deveCancelarAgendamentoMudandoStatusParaCancelado() {
        Veiculo ativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(true).build();
        Agendamento agendamento = Agendamento.builder()
            .id(1L).requisitante("Maria Santos").cargo("Assessora")
            .veiculo(ativo).dataInicio(inicio).dataFim(fim)
            .status(StatusAgendamento.ATIVO).build();

        when(agendamentoRepository.findById(1L)).thenReturn(Optional.of(agendamento));
        when(agendamentoRepository.save(any())).thenReturn(agendamento);

        agendamentoService.cancelar(1L);

        verify(agendamentoRepository).save(agendamento);
        assert agendamento.getStatus() == StatusAgendamento.CANCELADO;
    }

    @Test
    void deveLancarConflictQuandoHaConflitosFormulario() {
        Veiculo ativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(true).build();
        when(veiculoRepository.findById(1L)).thenReturn(Optional.of(ativo));
        when(agendamentoRepository.findConflitosAtivos(any(), any(), any())).thenReturn(Collections.emptyList());
        when(formularioRepository.findConflitos(any(), any(), any()))
            .thenReturn(List.of());

        // sem conflito — deve passar sem exception
        when(formularioRepository.findConflitos(any(), any(), any()))
            .thenReturn(List.of(new com.camara.veiculo.entity.Formulario()));

        assertThatThrownBy(() -> agendamentoService.criar(buildDTO(1L)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("registro de uso");
    }
}