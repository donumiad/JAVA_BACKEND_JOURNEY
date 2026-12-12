package br.com.raimundo.estoque;

import br.com.raimundo.estoque.model.Produto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:postgresql://localhost:5432/estoque_jpa_test")
class ProdutoLockOtimistaTest {

    @Autowired
    private EntityManagerFactory fabrica;

    @Test
    void deveRejeitarAlteracaoBaseadaEmVersaoAntiga() {
        Long produtoId = fabrica.callInTransaction(em -> {
            Produto mouse = new Produto(
                    "Mouse da aula 19", new BigDecimal("59.90"), null
            );
            mouse.adicionarEstoque(10);
            em.persist(mouse);
            return mouse.getId();
        });

        try {
            simularDoisOperadores(produtoId);

            Produto produtoConfirmado = fabrica.callInTransaction(em ->
                    em.find(Produto.class, produtoId)
            );

            assertEquals(12L, produtoConfirmado.getEstoque());
            assertEquals(1, produtoConfirmado.getVersao());
        } finally {
            fabrica.runInTransaction(em ->
                    em.remove(em.find(Produto.class, produtoId))
            );
        }
    }

    private void simularDoisOperadores(Long produtoId) {
        try (EntityManager emAna = fabrica.createEntityManager();
             EntityManager emBruno = fabrica.createEntityManager()) {

            EntityTransaction transacaoAna = emAna.getTransaction();
            EntityTransaction transacaoBruno = emBruno.getTransaction();

            try {
                transacaoAna.begin();
                Produto mouseDeAna = emAna.find(Produto.class, produtoId);

                transacaoBruno.begin();
                Produto mouseDeBruno = emBruno.find(Produto.class, produtoId);

                assertEquals(10L, mouseDeAna.getEstoque());
                assertEquals(10L, mouseDeBruno.getEstoque());
                assertEquals(mouseDeAna.getVersao(), mouseDeBruno.getVersao());

                mouseDeAna.adicionarEstoque(2);
                transacaoAna.commit();

                mouseDeBruno.adicionarEstoque(5);
                assertEquals(15L, mouseDeBruno.getEstoque());
                assertThrows(OptimisticLockException.class, emBruno::flush);
            } finally {
                if (transacaoBruno.isActive()) {
                    transacaoBruno.rollback();
                }
                if (transacaoAna.isActive()) {
                    transacaoAna.rollback();
                }
            }
        }
    }
}