package com.example.fcc.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object LocalToolRegistry {

    fun buildAnthropicToolsSchema(): JsonArray = buildJsonArray {
        add(buildJsonObject {
            put("name", "get_environment_capabilities")
            put(
                "description",
                "Inspeciona as capacidades reais do ambiente Android atual: workspace, diretório atual, status real do Shizuku, binários disponíveis, modelo ativo e estado do proxy. Use antes de presumir qualquer ferramenta ou permissão."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {})
            })
        })

        add(buildJsonObject {
            put("name", "run_terminal_command")
            put(
                "description",
                "Executa um comando shell não-interativo no terminal Android oculto do aplicativo e retorna stdout, stderr, exit_code e cwd. Somente cd isolado altera o diretório persistente; cwd opcional vale para esta chamada. O terminal local compartilha o UID do app: o cwd é lógico e não isola o sistema de arquivos; nunca acesse outros workspaces ou arquivos internos. Use apenas comandos reais e não-interativos."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("command", buildJsonObject {
                        put("type", "string")
                        put("description", "Comando shell a executar.")
                    })
                    put("description", buildJsonObject {
                        put("type", "string")
                        put("description", "Descrição curta da finalidade do comando.")
                    })
                    put("cwd", buildJsonObject {
                        put("type", "string")
                        put("description", "Diretório de trabalho opcional para esta execução.")
                    })
                    put("use_shizuku", buildJsonObject {
                        put("type", "boolean")
                        put("description", "Defina true somente se a operação exigir privilégio de shell (uid 2000) e o Shizuku estiver autorizado.")
                    })
                    put("timeout_ms", buildJsonObject {
                        put("type", "integer")
                        put("description", "Tempo máximo em milissegundos (1000 a 600000). Padrão: 120000.")
                    })
                })
                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("command")) })
            })
        })

        add(buildJsonObject {
            put("name", "verify_arm64_binary_execution")
            put(
                "description",
                "Prova de execução ARM64: copia o toybox fornecido pelo Android para os arquivos privados do app, compara o SHA-256 da origem e da cópia e executa somente `toybox echo FCC_ARM64_EXEC_OK`. Respeita a disponibilidade do executor local. Não recebe comandos nem caminhos do modelo."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {})
            })
        })

        add(buildJsonObject {
            put("name", "list_directory")
            put(
                "description",
                "Lista arquivos e subdiretórios em um caminho. Se omitido, lista o diretório de trabalho atual."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("path", buildJsonObject {
                        put("type", "string")
                        put("description", "Caminho absoluto permitido, relativo ao diretório atual ou ~/ relativo à raiz do workspace.")
                    })
                    put("max_depth", buildJsonObject {
                        put("type", "integer")
                        put("description", "Profundidade máxima de listagem (1 a 3). Padrão: 1.")
                    })
                })
            })
        })

        add(buildJsonObject {
            put("name", "read_file")
            put(
                "description",
                "Lê texto paginado por linhas. Para a primeira leitura ou conferência, informe somente path. Use a próxima chamada read_file devolvida no resultado. Para linha muito extensa, use somente path e start_char (posição UTF-16, base zero) e siga next_start_char. Não misture os modos. Os prefixos de numeração não fazem parte do arquivo."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("path", buildJsonObject {
                        put("type", "string")
                        put("description", "Caminho absoluto permitido, relativo ao diretório atual ou ~/ relativo à raiz do workspace.")
                    })
                    put("start_line", buildJsonObject {
                        put("type", "integer")
                        put("description", "Linha inicial (1-indexed). Padrão: 1.")
                    })
                    put("end_line", buildJsonObject {
                        put("type", "integer")
                        put("description", "Linha final (1-indexed). Padrão: linha inicial + 249.")
                    })
                    put("start_char", buildJsonObject {
                        put("type", "integer")
                        put("description", "Posição absoluta UTF-16, base zero, para ler até 12000 caracteres. Não combinar com start_line/end_line.")
                    })
                })
                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("path")) })
            })
        })

        add(buildJsonObject {
            put("name", "write_file")
            put(
                "description",
                "Cria um arquivo novo ou sobrescreve um arquivo existente após leitura integral da versão atual. Para mudanças localizadas use edit_file. Retorna o tamanho real gravado."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("path", buildJsonObject {
                        put("type", "string")
                        put("description", "Caminho relativo ao diretório atual, ~/ relativo à raiz do workspace ou caminho absoluto permitido.")
                    })
                    put("content", buildJsonObject {
                        put("type", "string")
                        put("description", "Conteúdo textual completo a gravar.")
                    })
                })
                put("required", buildJsonArray {
                    add(kotlinx.serialization.json.JsonPrimitive("path"))
                    add(kotlinx.serialization.json.JsonPrimitive("content"))
                })
            })
        })

        add(editFileSchema())
        extendedAgentToolSchemas().forEach { add(it) }

        add(buildJsonObject {
            put("name", "search_files")
            put(
                "description",
                "Busca texto ou nomes de arquivos dentro de um diretório."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("query", buildJsonObject {
                        put("type", "string")
                        put("description", "Texto ou trecho a buscar.")
                    })
                    put("path", buildJsonObject {
                        put("type", "string")
                        put("description", "Diretório raiz da busca (padrão: diretório atual; use ~/ para a raiz do workspace).")
                    })
                    put("regex", buildJsonObject { put("type", "boolean"); put("description", "Interpreta query como expressão regular RE2 (sem lookaround ou backreferences). Padrão: false.") })
                    put("glob", buildJsonObject { put("type", "string"); put("description", "Filtro de nome de arquivo com * e ?. Padrão: *.") })
                    put("context_lines", buildJsonObject { put("type", "integer"); put("description", "Linhas vizinhas por ocorrência (0 a 3). Padrão: 0.") })
                })
                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("query")) })
            })
        })

        add(buildJsonObject {
            put("name", "inspect_device_info")
            put(
                "description",
                "Obtém diagnóstico seguro e real do dispositivo Android (modelo, SDK, ABIs, armazenamento livre, Shizuku e estado do proxy local)."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {})
            })
        })

        add(buildJsonObject {
            put("name", "list_saved_credentials")
            put("description", "Use somente quando o usuário pedir para listar ou identificar credenciais salvas. A interface pede autorização e retorna apenas identificadores, rótulos e domínios, sem valores.")
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {})
            })
        })
        add(buildJsonObject {
            put("name", "request_secret")
            put(
                "description",
                "Solicita uma ou mais credenciais sem pedir que o usuário as envie no chat. Use quando precisar de um token, chave, senha, cookie, certificado ou outro dado sensível. A interface mostrará um botão para o usuário abrir um formulário seguro; a ferramenta aguarda o envio. Os valores nunca são retornados ao modelo, somente os nomes dos campos salvos. Preencha hosts com os domínios HTTPS exatos em que as credenciais serão usadas, sem protocolo, porta, caminho ou curingas. Sem hosts, as credenciais ficam salvas no Cofre, mas não autorizam envio por fetch_url."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("title", buildJsonObject { put("type", "string") })
                    put("message", buildJsonObject { put("type", "string") })
                    put("fields", buildJsonObject {
                        put("type", "array")
                        put("items", buildJsonObject {
                            put("type", "object")
                            put("properties", buildJsonObject {
                                put("name", buildJsonObject { put("type", "string") })
                                put("label", buildJsonObject { put("type", "string") })
                                put("hint", buildJsonObject { put("type", "string") })
                                put("placeholder", buildJsonObject { put("type", "string") })
                                put("secret", buildJsonObject {
                                    put("type", "boolean")
                                    put("description", "true para tokens, senhas, chaves, cookies e qualquer dado sensível; false somente para dados explicitamente públicos.")
                                })
                                put("multiline", buildJsonObject { put("type", "boolean") })
                                put("optional", buildJsonObject { put("type", "boolean") })
                                put("prefix", buildJsonObject { put("type", "string") })
                                put("min_length", buildJsonObject { put("type", "integer") })
                                put("max_length", buildJsonObject { put("type", "integer") })
                                put("charset", buildJsonObject { put("type", "string") })
                            })
                            put("required", buildJsonArray {
                                add(kotlinx.serialization.json.JsonPrimitive("name"))
                                add(kotlinx.serialization.json.JsonPrimitive("label"))
                            })
                        })
                    })
                    put("hosts", buildJsonObject {
                        put("type", "array")
                        put("description", "Domínios HTTPS exatos que receberão a credencial, por exemplo api.github.com para a API do GitHub. Não use a página onde a chave é criada, protocolo, porta, caminho ou curingas. Use [] somente para salvar sem autorizar nenhum host.")
                        put("items", buildJsonObject { put("type", "string") })
                    })
                    put("submit_label", buildJsonObject { put("type", "string") })
                    put("replace", buildJsonObject { put("type", "boolean") })
                })
                put("required", buildJsonArray {
                    add(kotlinx.serialization.json.JsonPrimitive("title"))
                    add(kotlinx.serialization.json.JsonPrimitive("message"))
                    add(kotlinx.serialization.json.JsonPrimitive("fields"))
                    add(kotlinx.serialization.json.JsonPrimitive("hosts"))
                })
            })
        })

        add(buildJsonObject {
            put("name", "fetch_url")
            put(
                "description",
                "Faz uma requisição HTTP/HTTPS e retorna status, final_url, content_type e body (truncado). response_format=text extrai conteúdo legível de páginas HTML em GET público; raw (padrão) preserva HTML original, código, RSS e respostas de APIs. Para usar credenciais, coloque {{secret:NOME}} somente em headers ou body: o app injeta o valor apenas em HTTPS para hosts autorizados e redige valores nas respostas. Quando houver placeholders, a interface pede permissão para uma única requisição e redirecionamentos não são seguidos."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("url", buildJsonObject {
                        put("type", "string")
                        put("description", "URL completa, incluindo https://.")
                    })
                    put("method", buildJsonObject {
                        put("type", "string")
                        put("description", "Método HTTP (GET, POST, PUT, PATCH, DELETE, HEAD). Padrão: GET.")
                    })
                    put("headers", buildJsonObject {
                        put("type", "object")
                        put("description", "Cabeçalhos HTTP opcionais (nome -> valor). Use {{secret:NOME}} para inserir uma credencial autorizada.")
                    })
                    put("body", buildJsonObject {
                        put("type", "string")
                        put("description", "Corpo da requisição (opcional). Placeholders {{secret:NOME}} são substituídos apenas para hosts HTTPS autorizados.")
                    })
                    put("response_format", buildJsonObject {
                        put("type", "string")
                        put("enum", buildJsonArray {
                            add(kotlinx.serialization.json.JsonPrimitive("raw"))
                            add(kotlinx.serialization.json.JsonPrimitive("text"))
                        })
                        put("description", "raw (padrão) mantém o corpo original; text para GET público sem corpo nem placeholders, extrai conteúdo HTML, título e metadados disponíveis.")
                    })
                })
                put("required", buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("url")) })
            })
        })

        add(buildJsonObject {
            put("name", "publish_preview")
            put(
                "description",
                "Publica uma página HTML/CSS/JS autocontida como prévia interativa. Para um arquivo HTML já salvo, informe apenas title e path, omitindo html e filename. Para criar uma nova prévia, informe title e html, com filename opcional, sem path."
            )
            put("input_schema", buildJsonObject {
                put("type", "object")
                put("properties", buildJsonObject {
                    put("title", buildJsonObject {
                        put("type", "string")
                        put("description", "Título curto exibido no cartão e no topo do preview.")
                    })
                    put("html", buildJsonObject {
                        put("type", "string")
                        put("description", "Documento HTML completo (incluindo <style> e <script> se necessário).")
                    })
                    put("filename", buildJsonObject {
                        put("type", "string")
                        put("description", "Nome opcional da prévia criada a partir de html.")
                    })
                    put("path", buildJsonObject {
                        put("type", "string")
                        put("description", "Arquivo HTML autocontido existente no workspace; use em vez de html e filename.")
                    })
                })
                put("required", buildJsonArray {
                    add(kotlinx.serialization.json.JsonPrimitive("title"))
                })
            })
        })
    }
}
