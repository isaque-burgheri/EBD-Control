package com.ebd.controle.data

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val ARQUIVO = "ebd-controle.db"

/*
 * Monta no disco um banco como o das versões antigas (SQL reconstruído a partir do
 * histórico do Git) e abre pelo mesmo `AppDatabase.get` que o app usa. O Room confere
 * o esquema depois das migrações e lança se algo não bater.
 *
 * O app liga `fallbackToDestructiveMigration`: uma migração faltando apagaria o banco
 * em silêncio. Por isso todo teste confere que os DADOS continuam lá.
 */
class MigracaoTest : BaseBancoTest() {

    @Before fun limpar() { fecharSingleton(); contexto.deleteDatabase(ARQUIVO) }
    @After fun depois() { fecharSingleton() }

    private fun fecharSingleton() {
        val campo = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        (campo.get(null) as AppDatabase?)?.close()
        campo.set(null, null)
    }

    private val sync = "`uid` TEXT, `updatedAt` INTEGER, `deleted` INTEGER"
    private fun tabela(nome: String, colunas: String) =
        "CREATE TABLE `$nome` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, $colunas, $sync)"

    private fun criarBanco(versao: Int) {
        val arquivo = contexto.getDatabasePath(ARQUIVO).apply { parentFile!!.mkdirs() }
        val db = SQLiteDatabase.openOrCreateDatabase(arquivo, null)
        val sql = mutableListOf(
            tabela("classes", "`nome` TEXT NOT NULL, `faixaEtaria` TEXT NOT NULL, `professores` TEXT NOT NULL"),
            tabela("alunos", "`classeId` INTEGER NOT NULL, `nome` TEXT NOT NULL, `dataNascimento` INTEGER, " +
                "`telefone` TEXT NOT NULL, `cargo` TEXT NOT NULL, `ativo` INTEGER NOT NULL"),
            tabela("presencas", "`chamadaId` INTEGER NOT NULL, `alunoId` INTEGER NOT NULL, " +
                "`presente` INTEGER NOT NULL, `biblia` INTEGER NOT NULL, `revista` INTEGER NOT NULL"),
            tabela("visitantes", "`nome` TEXT NOT NULL, `telefone` TEXT NOT NULL, `data` INTEGER NOT NULL, " +
                "`classeId` INTEGER, `observacao` TEXT NOT NULL, `convertido` INTEGER NOT NULL")
        )
        val chamadaBase = "`classeId` INTEGER NOT NULL, `data` INTEGER NOT NULL, `licao` INTEGER NOT NULL, " +
            "`oferta` REAL NOT NULL, `visitantes` INTEGER NOT NULL"
        if (versao <= 8) {
            sql += tabela("chamadas", "$chamadaBase, `dizimos` REAL NOT NULL")
            sql += tabela("financeiro", "`data` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `categoria` TEXT NOT NULL, " +
                "`valor` REAL NOT NULL, `descricao` TEXT NOT NULL, `chamadaId` INTEGER")
        } else {
            sql += tabela("chamadas", chamadaBase)
            sql += tabela("revistas_alunos", "`alunoId` INTEGER NOT NULL, `ano` INTEGER NOT NULL, " +
                "`trimestre` INTEGER NOT NULL, `temRevista` INTEGER NOT NULL, `pago` INTEGER NOT NULL")
        }
        if (versao in 7..8) {
            sql += tabela("revistas_precos", "`categoria` TEXT NOT NULL, `preco` REAL NOT NULL")
            sql += tabela("revistas_entregas", "`alunoId` INTEGER NOT NULL, `ano` INTEGER NOT NULL, " +
                "`trimestre` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `categoria` TEXT NOT NULL, `preco` REAL NOT NULL")
        }
        if (versao >= 8) {
            sql += "ALTER TABLE alunos ADD COLUMN especial INTEGER NOT NULL DEFAULT 0"
            sql += tabela("criterios_pontuacao", "`nome` TEXT NOT NULL, `pontos` INTEGER NOT NULL, " +
                "`grupo` TEXT NOT NULL, `porQuantidade` INTEGER NOT NULL, `ordem` INTEGER NOT NULL, `ativo` INTEGER NOT NULL")
            sql += tabela("pontos_lancamentos", "`alunoId` INTEGER NOT NULL, `criterioId` INTEGER NOT NULL, " +
                "`data` INTEGER NOT NULL, `pontos` INTEGER NOT NULL, `quantidade` INTEGER NOT NULL")
        }
        sql.forEach(db::execSQL)

        db.execSQL("INSERT INTO classes VALUES (1,'Classe Teste','','','c1',100,0)")
        db.execSQL("INSERT INTO alunos (id,classeId,nome,dataNascimento,telefone,cargo,ativo,uid,updatedAt,deleted) " +
            "VALUES (1,1,'Pessoa Teste',500000000000,'000','Professor',1,'a1',100,0)")
        db.execSQL("INSERT INTO chamadas (id,classeId,data,licao,oferta,visitantes,uid,updatedAt,deleted" +
            (if (versao <= 8) ",dizimos) VALUES (1,1,1700000000000,3,12.5,1,'ch1',100,0,9.0)"
             else ") VALUES (1,1,1700000000000,3,12.5,1,'ch1',100,0)"))
        db.execSQL("INSERT INTO presencas VALUES (1,1,1,1,1,0,'ch1:a1',100,0)")
        db.execSQL("INSERT INTO visitantes VALUES (1,'Visitante Teste','111',1700000000000,1,'',0,'v1',100,0)")
        // Casos da marcação de professor feita na 9->10.
        db.execSQL("INSERT INTO classes VALUES (2,'Professores','','','c2',100,0)")
        fun aluno(id: Int, classe: Int, cargo: String, excluido: Int) = db.execSQL(
            "INSERT INTO alunos (id,classeId,nome,telefone,cargo,ativo,uid,updatedAt,deleted) " +
                "VALUES ($id,$classe,'Pessoa $id','','$cargo',1,'a$id',100,$excluido)")
        aluno(2, 1, "Membro", 0)
        aluno(3, 2, "Membro", 0)
        aluno(4, 1, "Líder", 0)
        aluno(5, 1, "Professor", 1)
        db.version = versao
        db.close()
    }

    private fun migraSemPerderDados(versao: Int) = runBlocking {
        criarBanco(versao)
        val db = AppDatabase.get(contexto)
        assertEquals("Classe Teste", db.classeDao().porUid("c1")!!.nome)
        assertEquals(5, db.alunoDao().todosIncl().size)
        assertEquals(
            setOf("a1", "a3", "a4"),
            db.alunoDao().todosIncl().filter { it.professor }.map { it.uid }.toSet()
        )
        // Quem vinha de antes da 8 precisa receber os critérios na própria migração.
        if (versao < 8) assertEquals(15, db.criterioPontuacaoDao().todosIncl().size)
        val aluno = db.alunoDao().porUid("a1")!!
        assertEquals(500_000_000_000L, aluno.dataNascimento)
        assertEquals("000", aluno.telefone)
        assertEquals(100L, aluno.updatedAt)
        assertEquals(12.5, db.chamadaDao().todosIncl().single().oferta, 0.001)
        assertEquals("ch1:a1", db.presencaDao().todosIncl().single().uid)
        assertEquals("v1", db.visitanteDao().todosIncl().single().uid)
    }

    @Test fun da6ParaAtual() { migraSemPerderDados(6) }
    @Test fun da7ParaAtual() { migraSemPerderDados(7) }
    @Test fun da8ParaAtual() { migraSemPerderDados(8) }
    @Test fun da9ParaAtual() { migraSemPerderDados(9) }

    @Test
    fun entregaDeRevistaViraRevistaDoTrimestre() = runBlocking {
        criarBanco(8)
        val bruto = SQLiteDatabase.openDatabase(contexto.getDatabasePath(ARQUIVO).path, null, SQLiteDatabase.OPEN_READWRITE)
        bruto.execSQL("INSERT INTO revistas_entregas VALUES (1,1,2026,3,'FISICA','',10.0,'r1',100,0)")
        // Segunda entrega no mesmo trimestre: precisa virar uma linha só.
        bruto.execSQL("INSERT INTO revistas_entregas VALUES (2,1,2026,3,'DIGITAL','',5.0,'r2',90,0)")
        bruto.close()
        val revista = AppDatabase.get(contexto).revistaAlunoDao().todosIncl().single()
        assertTrue(revista.temRevista)
        assertEquals(false, revista.pago)
    }

    @Test
    fun instalacaoLimpaSemeiaOs15CriteriosComCarimboZero() = runBlocking {
        val criterios = AppDatabase.get(contexto).criterioPontuacaoDao().todosIncl()
        assertEquals(15, criterios.size)
        assertTrue(criterios.all { it.updatedAt == 0L && it.uid!!.startsWith("seed:criterio:") })
    }
}
