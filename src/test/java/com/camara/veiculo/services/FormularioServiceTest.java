package com.camara.veiculo.services;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

import com.camara.veiculo.dto.request.FormularioRequestDTO;
import com.camara.veiculo.dto.response.FormularioResponseDTO;
import com.camara.veiculo.entity.Formulario;
import com.camara.veiculo.entity.Veiculo;
import com.camara.veiculo.exception.ConflictException;
import com.camara.veiculo.exception.ResourceNotFoundException;
import com.camara.veiculo.repository.AgendamentoRepository;
import com.camara.veiculo.repository.FormularioRepository;
import com.camara.veiculo.repository.VeiculoRepository;
import com.camara.veiculo.service.FormularioService;

@ExtendWith(MockitoExtension.class)
class FormularioServiceTest {

    @Mock FormularioRepository formularioRepository;
    @Mock VeiculoRepository veiculoRepository;
    @Mock AgendamentoRepository agendamentoRepository;
    @InjectMocks FormularioService formularioService;

    private final LocalDateTime saida = LocalDateTime.now().plusDays(1);
    private final LocalDateTime retorno = LocalDateTime.now().plusDays(1).plusHours(4);

    private FormularioRequestDTO buildDTO(Long veiculoId) {
        return new FormularioRequestDTO(
            "João Silva", "Vereador", veiculoId,
            saida, retorno,
            "Câmara → Prefeitura", "Reunião", 15000, null, null
        );
    }

    @Test
   void deveLancarNotFoundQuandoVeiculoNaoExiste() {
    when(veiculoRepository.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> formularioService.criar(buildDTO(99L)))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining("encontrado"); // ← sem o id
}

    @Test
    void deveLancarConflictQuandoVeiculoInativo() {
        Veiculo inativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(false).build();
        when(veiculoRepository.findById(1L)).thenReturn(Optional.of(inativo));

        assertThatThrownBy(() -> formularioService.criar(buildDTO(1L)))
            .isInstanceOf(ConflictException.class)
            .hasMessageContaining("inativo");
    }

    @Test
void deveLancarExceptionQuandoDataRetornoAntesDaSaida() {
    Veiculo ativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(true).build();
    when(veiculoRepository.findById(1L)).thenReturn(Optional.of(ativo));

    FormularioRequestDTO dto = new FormularioRequestDTO(
        "João Silva", "Vereador", 1L,
        retorno, saida, // datas invertidas
        "Câmara → Prefeitura", "Reunião", 15000, null, null
    );

    assertThatThrownBy(() -> formularioService.criar(dto))
        .isInstanceOf(ConflictException.class) // ← era IllegalArgumentException
        .hasMessageContaining("Data de retorno prevista deve ser posterior");
}

    @Test
    void deveLancarConflictQuandoHaConflitosFormulario() {
    Veiculo ativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(true).build();
    when(veiculoRepository.findById(1L)).thenReturn(Optional.of(ativo));
    when(formularioRepository.findConflitos(any(), any(), any()))
        .thenReturn(List.of(new Formulario()));

    assertThatThrownBy(() -> formularioService.criar(buildDTO(1L)))
        .isInstanceOf(ConflictException.class)
        .hasMessageContaining("Veiculo ocupado no periodo informado"); // ← mensagem real
}

    @Test
    void deveCriarFormularioComSucesso() {
        Veiculo ativo = Veiculo.builder().id(1L).nome("Carro").placa("ABC-1234").ativo(true).build();
        Formulario salvo = Formulario.builder()
            .id(1L).requisitante("João Silva").cargo("Vereador")
            .veiculo(ativo).dataSaida(saida).dataRetornoPrevista(retorno)
            .itinerario("Câmara → Prefeitura").justificativa("Reunião")
            .odometroSaida(15000).build();

        when(veiculoRepository.findById(1L)).thenReturn(Optional.of(ativo));
        when(formularioRepository.findConflitos(any(), any(), any())).thenReturn(Collections.emptyList());
        when(agendamentoRepository.findConflitosAtivos(any(), any(), any())).thenReturn(Collections.emptyList());
        when(formularioRepository.save(any())).thenReturn(salvo);

        FormularioResponseDTO resultado = formularioService.criar(buildDTO(1L));

        assertThat(resultado).isNotNull();
        assertThat(resultado.requisitante()).isEqualTo("João Silva");
        assertThat(resultado.veiculoNome()).isEqualTo("Carro");
    }
}