package com.exemplo.app;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** O que uma pessoa veria numa página, sem as marcas do HTML. */
public record PaginaLida(Document documento) {

    public static PaginaLida de(String html) throws Exception {
        return new PaginaLida(DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(html))));
    }

    /** As linhas são os links delas; a do "E mais" tem uma frase só e vários links. */
    public record Bloco(String projeto, List<String> frases, List<Link> linhas, List<Link> fora) {
    }

    public record Link(String texto, String endereco) {
    }

    /** Os projetos do dia, na ordem da página. */
    public List<Bloco> blocos() {
        return comClasse(documento.getDocumentElement(), "projeto").stream()
                .map(bloco -> new Bloco(texto(elementos(bloco, "h2", tudo -> true).getFirst()),
                        elementos(bloco, "li", tudo -> true).stream().map(PaginaLida::texto).toList(),
                        elementos(bloco, "li", tudo -> true).stream().flatMap(linha -> links(linha).stream()).toList(),
                        comClasse(bloco, "fora").stream().flatMap(fora -> links(fora).stream()).toList())).toList();
    }

    /** Os dias do calendário com ações, como links, na ordem da página. */
    public List<Link> calendario() {
        return comClasse(documento.getDocumentElement(), "calendario").stream().flatMap(mes -> links(mes).stream()).toList();
    }

    /** As linhas de "Merece atenção". */
    public List<Link> avisos() {
        return comClasse(documento.getDocumentElement(), "atencao").stream().flatMap(atencao -> links(atencao).stream()).toList();
    }

    /** Cada projeto com as frases dele: "loja-api: Criou 1 arquivo; Acessou o site spring.io". */
    public List<String> resumo() {
        return blocos().stream().map(bloco -> bloco.projeto() + ": " + String.join("; ", bloco.frases())).toList();
    }

    public List<Link> links() {
        return links(documento.getDocumentElement());
    }

    /** Os textos dos elementos com uma classe, na ordem da página. */
    public List<String> textos(String classe) {
        return comClasse(documento.getDocumentElement(), classe).stream().map(PaginaLida::texto).toList();
    }

    /** Dentro de cada elemento de uma classe, os textos dos elementos de outra. */
    public List<List<String>> textos(String fora, String dentro) {
        return comClasse(documento.getDocumentElement(), fora).stream()
                .map(elemento -> comClasse(elemento, dentro).stream().map(PaginaLida::texto).toList()).toList();
    }

    public String texto() {
        return texto(elementos(documento.getDocumentElement(), "main", tudo -> true).getFirst());
    }

    private static List<Link> links(Element dono) {
        return elementos(dono, "a", tudo -> true).stream()
                .map(link -> new Link(texto(link), link.getAttribute("href"))).toList();
    }

    private static List<Element> comClasse(Element dono, String classe) {
        return elementos(dono, "*", elemento -> List.of(elemento.getAttribute("class").split(" ")).contains(classe));
    }

    private static List<Element> elementos(Element dono, String nome, Predicate<Element> filtro) {
        NodeList achados = dono.getElementsByTagName(nome);
        List<Element> elementos = new ArrayList<>();
        for (int i = 0; i < achados.getLength(); i++) {
            Element elemento = (Element) achados.item(i);
            if (filtro.test(elemento)) {
                elementos.add(elemento);
            }
        }
        return elementos;
    }

    private static String texto(Element elemento) {
        return elemento.getTextContent().strip().replaceAll("\\s+", " ");
    }
}
