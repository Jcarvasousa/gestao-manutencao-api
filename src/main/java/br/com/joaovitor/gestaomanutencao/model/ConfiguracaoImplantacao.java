package br.com.joaovitor.gestaomanutencao.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Tabela singleton: sempre uma única linha com id fixo (ver ImplantacaoService.ID_UNICO).
@Entity
@Table(name = "configuracao_implantacao")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConfiguracaoImplantacao {

    @Id
    private Long id;

    @Column(nullable = false)
    private Boolean implantacaoAtiva = true;
}
