# Ritmo Watch
Aplicação Wear OS nativa para os relógios Galaxy. Usa a conta e a cópia do Ritmo na nuvem. Não contém dados pessoais nem palavras-passe.
## Compilação
Android Studio: abrir esta pasta, sincronizar Gradle, selecionar dispositivo Wear OS e Run. Ou JDK 17, Android SDK 35, Gradle 8.9: `gradle :app:assembleDebug`.
O workflow Ritmo Watch APK compila um APK de desenvolvimento (não publicado na Play Store).
## Instalação pessoal
Com o relógio e o computador na mesma rede, ativar as opções de programador e depuração sem fios no relógio. Emparelhar pelo Android Studio ou `adb pair IP:PORTA_EMPARELHAMENTO`, depois `adb connect IP:PORTA_DEPURACAO` e `adb install -r app-debug.apk`. Usar as portas apresentadas pelo relógio; podem ser diferentes. Desligar depuração após a instalação.
## Utilização
Ativa primeiro a sincronização na app Ritmo do telemóvel. Entra no relógio com a mesma conta. A agenda pode ser consultada a partir da última cópia; concluir requer rede e consulta da última revisão. Não existe envio de plano vazio nem criação de registos remotos. Se houver alterações concorrentes, a app preserva os restantes campos e compara a revisão.
Na lista de painéis do Wear OS, adicionar Ritmo. O painel usa a última cópia sincronizada, não uma consulta contínua à nuvem.
Os lembretes locais são opcionais, aproximados (10 min antes), dependem de a agenda ter sido sincronizada e não sobrevivem à reinicialização sem abrir a app. Para evitar alertas duplicados, desativa a duplicação das notificações do telemóvel ou mantém os lembretes locais desligados.
## Estado
Projeto inicial. O APK e a comunicação real com o relógio precisam de testes; a aplicação web não é alterada por esta branch.
