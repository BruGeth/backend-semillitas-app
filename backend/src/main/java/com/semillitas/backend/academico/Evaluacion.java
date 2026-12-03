package com.semillitas.backend.academico;

import com.semillitas.backend.common.RelojLima;
import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.usuario.Usuario;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "evaluacion")
@Getter
@Setter
@NoArgsConstructor
public class Evaluacion {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(optional = false, fetch = FetchType.EAGER)
  @JoinColumn(name = "nino_id")
  private Nino nino;

  @ManyToOne(optional = false, fetch = FetchType.EAGER)
  @JoinColumn(name = "docente_id")
  private Usuario docente;

  @Column(nullable = false, length = 50)
  private String area;

  @Column(nullable = false, length = 20)
  private String periodo;

  @Column(nullable = false, length = 2)
  private String calificacion; // AD, A, B, C

  @Column(columnDefinition = "TEXT")
  private String conclusion;

  @Column(nullable = false)
  private LocalDate fecha = RelojLima.hoy();
}
