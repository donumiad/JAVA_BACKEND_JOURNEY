package br.com.raimundo.estoque;

import br.com.raimundo.estoque.model.Dimensoes;
import br.com.raimundo.estoque.model.Produto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:postgresql://localhost:5432/estoque_jpa_test")
@Transactional
class ProdutoContextoPersistenciaTest {

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void deveReutilizarOProdutoAteLimparOContexto() {
        Produto mouse = new Produto(
                "Mouse da aula 14",
                new BigDecimal("59.90"),
                new Dimensoes(6, 4, 10)
        );

        entityManager.persist(mouse);
        entityManager.flush();
        Long id = mouse.getId();
        entityManager.clear();

        Produto primeiraBusca = entityManager.find(Produto.class, id);
        Produto segundaBusca = entityManager.find(Produto.class, id);
        assertSame(primeiraBusca, segundaBusca);

        entityManager.clear();

        Produto terceiraBusca = entityManager.find(Produto.class, id);
        assertNotSame(primeiraBusca, terceiraBusca);
        assertEquals(id, terceiraBusca.getId());
    }
}