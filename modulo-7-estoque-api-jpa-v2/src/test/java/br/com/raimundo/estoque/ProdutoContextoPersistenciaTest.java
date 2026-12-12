package br.com.raimundo.estoque;

import br.com.raimundo.estoque.model.Dimensoes;
import br.com.raimundo.estoque.model.Movimentacao;
import br.com.raimundo.estoque.model.Produto;
import br.com.raimundo.estoque.repository.ProdutoRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:postgresql://localhost:5432/estoque_jpa_test")
@Transactional
class ProdutoContextoPersistenciaTest {

    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private ProdutoRepository produtoRepository;



    @Test
    void deveAguardarLiberacaoDoBloqueioPessimista() {

        Long id = 24L;

        System.out.println("=== BRUNO SOLICITOU O PRODUTO ===");

        Produto produto = produtoRepository
                .buscarParaMovimentar(id)
                .orElseThrow();

        System.out.println("=== BRUNO OBTEVE O PRODUTO ===");

        assertEquals("Mouse bloqueio pessimista", produto.getNome());
        assertEquals(12L, produto.getEstoque());
        assertEquals(1L, produto.getVersao());

        produto.adicionarEstoque(5);

        entityManager.flush();

        assertEquals(17L, produto.getEstoque());
        assertEquals(2L, produto.getVersao());

        TestTransaction.flagForCommit();
        TestTransaction.end();

        System.out.println("=== BRUNO FINALIZOU ===");
    }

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

    @Test
    void deveSincronizarAlteracoesAoExecutarFlushAntesDoClear() {

        Produto teclado = new Produto(
                "Teclado",
                new BigDecimal("150.00"),
                new Dimensoes(45, 5, 15)
        );

        Produto mouse = new Produto(
                "Mouse",
                new BigDecimal("80.00"),
                new Dimensoes(6, 4, 10)
        );

        teclado.adicionarEstoque(10);
        mouse.adicionarEstoque(10);

        entityManager.persist(teclado);
        entityManager.persist(mouse);

        entityManager.flush();

        Long tecladoId = teclado.getId();
        Long mouseId = mouse.getId();

        teclado.adicionarEstoque(5);
        mouse.adicionarEstoque(10);

        entityManager.flush();
        entityManager.clear();

        assertEquals(15L, teclado.getEstoque());
        assertEquals(20L, mouse.getEstoque());

        assertFalse(entityManager.contains(teclado));
        assertFalse(entityManager.contains(mouse));

        Produto teclado2 = entityManager.find(Produto.class,tecladoId);
        Produto mouse2 = entityManager.find(Produto.class,mouseId);

        assertEquals(15, teclado2.getEstoque());
        assertEquals(20, mouse2.getEstoque());
    }

    @Test
    void deveCopiarEstadoDaEntidadeDetachedAoExecutarMerge() {

        Produto produtoA = new Produto(
                "Teclado Merge",
                new BigDecimal("150.00"),
                new Dimensoes(45, 5, 15)
        );

        produtoA.adicionarEstoque(10);

        entityManager.persist(produtoA);
        entityManager.flush();

        Long id = produtoA.getId();

        entityManager.detach(produtoA);

        produtoA.adicionarEstoque(5);

        Produto produtoB = entityManager.merge(produtoA);

        assertFalse(entityManager.contains(produtoA));
        assertTrue(entityManager.contains(produtoB));

        assertNotSame(produtoA, produtoB);
        assertEquals(produtoA.getId(), produtoB.getId());

        produtoA.adicionarEstoque(10);
        produtoB.adicionarEstoque(3);

        entityManager.flush();
        entityManager.clear();

        Produto produtoC = entityManager.find(Produto.class, produtoB.getId());

        assertEquals(25, produtoA.getEstoque());
        assertEquals(18, produtoB.getEstoque());
        assertEquals(18, produtoC.getEstoque());

        assertFalse(entityManager.contains(produtoA));
        assertFalse(entityManager.contains(produtoB));
        assertTrue(entityManager.contains(produtoC));
            }

    @Test
    void deveRestaurarEstadoDoProdutoAoExecutarRefresh() {

        Produto produto = new Produto(
                "Teclado Refresh",
                new BigDecimal("150.00"),
                new Dimensoes(45, 5, 15)
        );

        produto.adicionarEstoque(10);

        entityManager.persist(produto);
        entityManager.flush();

        Long id = produto.getId();

        entityManager.clear();

        Produto produtoA = entityManager.find(Produto.class, id);

        produtoA.adicionarEstoque(20);
        assertEquals(30,produtoA.getEstoque());

        entityManager.refresh(produtoA);

        assertEquals(10, produtoA.getEstoque());
        assertTrue(entityManager.contains(produtoA));

        Produto produtoB = entityManager.find(Produto.class, id);
        assertSame(produtoA, produtoB);

        entityManager.flush();

    }

    @Test
    void deveListarMovimentacoesComNomeDoProduto() {
        Produto teclado = new Produto(
                "Teclado", new BigDecimal("150.00"), new Dimensoes(45, 5, 15));
        Produto mouse = new Produto(
                "Mouse", new BigDecimal("80.00"), new Dimensoes(6, 4, 10));

        entityManager.persist(teclado);
        entityManager.persist(mouse);

        Movimentacao primeira = Movimentacao.entrada(teclado, 5);
        Movimentacao segunda = Movimentacao.entrada(mouse, 3);
        Movimentacao terceira = Movimentacao.entrada(teclado, 2);

        entityManager.persist(primeira);
        entityManager.persist(segunda);
        entityManager.persist(terceira);

        entityManager.flush();
        List<Long> ids = List.of(primeira.getId(), segunda.getId(), terceira.getId());
        entityManager.clear();

        System.out.println("=== BUSCA DAS MOVIMENTACOES ===");
        var grafo = entityManager.createEntityGraph(Movimentacao.class);
        grafo.addAttributeNodes("produto");

        List<Movimentacao> resultado = entityManager.createQuery("""
        select m from Movimentacao m
        where m.id in :ids
        order by m.id
        """, Movimentacao.class)
                .setParameter("ids", ids)
                .setHint("jakarta.persistence.loadgraph", grafo)
                .getResultList();

        System.out.println("=== LEITURA DOS NOMES ===");
        assertEquals(3, resultado.size());
        assertEquals("Teclado", resultado.get(0).getProduto().getNome());
        assertEquals("Mouse", resultado.get(1).getProduto().getNome());
        assertEquals("Teclado", resultado.get(2).getProduto().getNome());
    }

    @Test
    void deveManterEstoqueNoBancoAoAlterarProdutoDetached() {
        Produto teclado = new Produto(
                "Teclado detach", new BigDecimal("150.00"), new Dimensoes(45, 5, 15));
        teclado.adicionarEstoque(10);
        entityManager.persist(teclado);
        entityManager.flush();

        Long id = teclado.getId();
        entityManager.clear();
        Produto produto = entityManager.find(Produto.class, id);

        assertTrue(entityManager.contains(produto));

        produto.adicionarEstoque(2);
        produto.adicionarEstoque(3);

        System.out.println("=== PRIMEIRO FLUSH ===");
        entityManager.flush();

        System.out.println("=== SEGUNDO FLUSH ===");
        entityManager.flush();

        System.out.println("=== FIM DOS FLUSHES ===");

        TestTransaction.flagForCommit();
        TestTransaction.end();

        TestTransaction.start();
        Produto relido = entityManager.find(Produto.class, id);
        long estoqueGravado = relido.getEstoque();

        // O saldo já foi lido. Excluímos o registro criado pelo próprio teste.
        entityManager.remove(relido);
        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertEquals(15L, estoqueGravado);
    }
}