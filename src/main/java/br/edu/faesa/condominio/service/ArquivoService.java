package br.edu.faesa.condominio.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Guarda as fotos anexadas na conclusão do serviço (RF18). */
@Service
public class ArquivoService {

    private static final Set<String> EXTENSOES = Set.of("jpg", "jpeg", "png", "webp");

    private final Path pasta;

    public ArquivoService(@Value("${app.uploads-dir:./dados/uploads}") String pasta) {
        this.pasta = Path.of(pasta).toAbsolutePath().normalize();
    }

    /** Salva a imagem com um nome gerado e devolve esse nome; devolve null se nenhum arquivo foi enviado. */
    public String salvarImagem(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            return null;
        }
        String original = arquivo.getOriginalFilename() == null ? "" : arquivo.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!EXTENSOES.contains(ext)) {
            throw new RegraNegocioException("A foto deve ser JPG, PNG ou WEBP.");
        }
        String nome = UUID.randomUUID() + "." + ext;
        try (InputStream in = arquivo.getInputStream()) {
            Files.createDirectories(pasta);
            Files.copy(in, pasta.resolve(nome), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RegraNegocioException("Não foi possível salvar a foto.");
        }
        return nome;
    }

    /** Caminho do arquivo, validando o nome para impedir acesso fora da pasta de uploads. */
    public Path caminho(String nome) {
        if (nome == null || !nome.matches("[0-9a-fA-F-]{36}\\.(jpg|jpeg|png|webp)")) {
            return null;
        }
        Path p = pasta.resolve(nome).normalize();
        return p.startsWith(pasta) && Files.exists(p) ? p : null;
    }
}
