package com.ebd.controle.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A URL do script mora em shared_prefs/settings.xml e dá acesso total à planilha. Nenhuma das
 * duas regras de backup (Android 11 e anteriores, e 12+) pode deixá-la ir para a nuvem do Google.
 */
class UrlForaDoBackupTest {
    private fun xml(nome: String) = File("src/main/res/xml/$nome").readText()

    @Test
    fun regrasAntigasExcluemAsPreferencias() {
        assertTrue(xml("backup_rules.xml").contains("""<exclude domain="sharedpref" path="settings.xml" />"""))
    }

    @Test
    fun regrasNovasExcluemAsPreferenciasDaNuvem() {
        val nuvem = xml("data_extraction_rules.xml").substringAfter("<cloud-backup>").substringBefore("</cloud-backup>")
        assertTrue(nuvem.contains("""<exclude domain="sharedpref" path="settings.xml" />"""))
    }
}
