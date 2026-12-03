package com.example.jylos.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.jylos.data.dao.filesystem.FrontmatterHandler;
import com.example.jylos.data.dao.filesystem.NoteDAOFileSystem;
import com.example.jylos.data.models.Note;
import com.example.jylos.data.models.Tag;

/**
 * {@link FrontmatterHandler#propertiesOf}: the properties of a note as they would be written,
 * by key, in their order, with the type each value is read as (what Bases and the templates
 * read). A characterization: it fixes what the method gives, values and types, so that reading
 * them another way gives the same.
 */
class FrontmatterPropertiesOfTest {

    @TempDir
    Path vault;

    /** A value with its type, so an integer and a long, or a text and a number, differ. */
    private static String typed(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder out = new StringBuilder("{");
            map.forEach((key, item) -> out.append(key).append('=').append(typed(item)).append(", "));
            return out.append('}').toString();
        }
        if (value instanceof List<?> list) {
            StringBuilder out = new StringBuilder("[");
            list.forEach(item -> out.append(typed(item)).append(", "));
            return out.append(']').toString();
        }
        return value.getClass().getSimpleName() + ":" + value;
    }

    private Note read(String name, String text) throws Exception {
        Files.writeString(vault.resolve(name), text, StandardCharsets.UTF_8);
        return new NoteDAOFileSystem(vault.toString()).getNoteById(name);
    }

    private static final String TYPES = """
            ---
            aliases: [Mi ficha]
            tags: [libro, scifi]
            author: Herbert
            status: leído
            source_url: https://example.org/a
            n: 12
            x: 1.5
            big: 12345678901
            ok: true
            vacio:
            s: "007"
            d: 2024-01-15
            yes: yes
            lista: [a, 1]
            anidado:
              a: 1
              b: [x]
            orden: {z: 1, a: 2}
            enorme: 123456789012345678901234567890
            ---
            Texto con #libro y #extra.
            """;

    @Test
    void everyKindOfValueWithItsType() throws Exception {
        Note note = read("Tipos.md", TYPES);

        assertEquals("{tags=[String:scifi, ], aliases=[String:Mi ficha, ], author=String:Herbert, status=String:leído, "
                + "source_url=String:https://example.org/a, n=Integer:12, x=Double:1.5, big=Long:12345678901, "
                + "ok=Boolean:true, vacio=null, s=String:007, d=String:2024-01-15, yes=String:yes, "
                + "lista=[String:a, Integer:1, ], anidado={a=Integer:1, b=[String:x, ], }, orden={z=Integer:1, a=Integer:2, }, "
                + "enorme=BigInteger:123456789012345678901234567890, }",
                typed(FrontmatterHandler.propertiesOf(note)));
    }

    /** As the properties panel leaves a note: values typed as text, a tag added, one property taken out. */
    @Test
    void valuesEditedAsTextAreReadAsTheyWouldBeWritten() throws Exception {
        Note note = read("Tipos.md", TYPES);
        Map<String, String> custom = new LinkedHashMap<>(note.getCustomProperties());
        custom.put("n", "610");
        custom.put("lista", "[a, b]");
        custom.put("x", "2.5");
        custom.put("ok", "false");
        custom.put("nuevo", "texto");
        custom.put("cero", "007");
        custom.remove("big");
        note.setCustomProperties(custom);
        note.addTag(new Tag("añadida"));
        note.setStatus("leyendo");

        assertEquals("{tags=[String:añadida, String:scifi, ], aliases=[String:Mi ficha, ], author=String:Herbert, "
                + "status=String:leído, source_url=String:https://example.org/a, n=Integer:610, x=Double:2.5, "
                + "ok=Boolean:false, vacio=null, s=String:007, d=String:2024-01-15, yes=String:yes, "
                + "lista=[String:a, String:b, ], anidado={a=Integer:1, b=[String:x, ], }, orden={z=Integer:1, a=Integer:2, }, "
                + "enorme=BigInteger:123456789012345678901234567890, nuevo=String:texto, "
                + "cero=Integer:7, }",
                typed(FrontmatterHandler.propertiesOf(note)));
    }

    @Test
    void theFieldsOfAnOlderJylosAreNotProperties() throws Exception {
        Note note = read("Vieja.md", "---\nid: Vieja.md\ntitle: Vieja\ncreated: '2025-03-01T10:00:00Z'\nmodified: x\n"
                + "favorite: true\npinned: false\ndeleted: false\nprioridad: 3\n---\ntexto\n");

        assertEquals("{prioridad=Integer:3, }", typed(FrontmatterHandler.propertiesOf(note)));
    }

    @Test
    void aTaskKeepsItsFields() throws Exception {
        Note note = read("Tarea.md", "---\nis_todo: true\ntodo_due: 2024-05-01\nestado: hecho\n---\ntexto\n");

        assertEquals("{is_todo=Boolean:true, todo_due=String:2024-05-01, estado=String:hecho, }",
                typed(FrontmatterHandler.propertiesOf(note)));
    }

    @Test
    void aNoteWithOnlyTagsInItsTextHasNoProperties() throws Exception {
        assertEquals("{}", typed(FrontmatterHandler.propertiesOf(read("Solo.md", "Solo #inline\n"))));
    }

    @Test
    void aPrivateNoteSaysSo() throws Exception {
        Note note = read("Privada.md", "---\nprivate: true\nclave: 1\n---\ntexto\n");

        assertEquals(typed(FrontmatterHandler.propertiesOf(note)).contains("private=Boolean:true"), true,
                typed(FrontmatterHandler.propertiesOf(note)));
    }
}
