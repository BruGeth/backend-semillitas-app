package com.semillitas.backend.academico;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluacionRepository extends JpaRepository<Evaluacion, Long> {

  List<Evaluacion> findByNinoIdOrderByFechaDescIdDesc(Long ninoId);

  Optional<Evaluacion> findByNinoIdAndAreaAndPeriodo(Long ninoId, String area, String periodo);

  List<Evaluacion> findByNinoSalonIdAndAreaAndPeriodoOrderByNinoApellidosAscNinoNombresAsc(
      Long salonId, String area, String periodo);

  List<Evaluacion> findByNinoSalonIdOrderByFechaDescIdDesc(Long salonId);
}
