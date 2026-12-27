# Login com o Google e análises no Drive

O app só consegue entrar na conta Google depois de ser registrado uma vez no Google Cloud. Não há senha nem chave para colocar no código: o Google reconhece o app pelo nome do pacote e pela assinatura (SHA-1).

## Registro no Google Cloud (uma vez)

1. Abra <https://console.cloud.google.com/> e crie um projeto, por exemplo `DataVance`.
2. Em **APIs e serviços → Biblioteca**, procure **Google Drive API** e clique em **Ativar**.
3. Em **Google Auth Platform**, preencha o nome do app (`DataVance`) e o e-mail de suporte, com público **Externo**.
4. Em **Público-alvo**, adicione em **Usuários de teste** o e-mail de quem vai testar.
5. Em **Acesso a dados**, adicione o escopo `https://www.googleapis.com/auth/drive.file`.
6. Em **Clientes → Criar cliente**, escolha o tipo **Android** e informe:
   - Nome do pacote: `com.datavance.mobile`
   - SHA-1: `7A:DF:B9:BD:FE:17:7F:55:AB:BA:45:1B:7E:A1:70:CC:A2:7A:5C:EB`

Esse SHA-1 é o da chave de teste deste computador. Um APK assinado com outra chave (outro computador, versão de release ou Play Store) precisa de mais um cliente Android, com o SHA-1 dele. O script `assinar-release.ps1` mostra o SHA-1 da versão de release.

Enquanto o projeto estiver em **Teste**, só os usuários de teste entram (até 100), e a autorização vence a cada 7 dias. Para liberar a todos, use **Publicar app**. O escopo `drive.file` é classificado pelo Google como não confidencial e pede só a verificação básica.

## Como funciona no app

- **Permissão:** com `drive.file`, o app só enxerga os arquivos que ele mesmo criou.
- **O que é salvo:** um arquivo `.txt` por análise, na pasta `DataVance` do Drive. Ele traz o relatório legível e, no fim, uma linha com os dados e as opções, usada para reabrir a análise. Os gráficos não vão no arquivo; o app os redesenha ao reabrir.
- **Reabrir:** o app recalcula a partir dos dados salvos. Cada salvamento cria um arquivo novo.
- **No celular:** fica guardado só o e-mail conectado. O token de acesso é pedido ao Google Play services quando necessário.
- **Sair desta conta:** o app esquece a conta; os arquivos continuam no Drive. Para retirar a permissão, use <https://myaccount.google.com/connections>.

## Mensagens de erro

| Mensagem | Causa provável |
|---|---|
| "Este app ainda não está registrado…" | Pacote ou SHA-1 diferente do cadastrado (passo 6) |
| "A API do Google Drive não está ativada…" | Falta o passo 2 |
| O Google diz que o acesso está bloqueado | E-mail fora da lista de usuários de teste (passo 4) |
