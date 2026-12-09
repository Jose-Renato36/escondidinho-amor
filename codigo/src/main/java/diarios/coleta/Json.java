package diarios.coleta;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

public class Json {

    private static final ObjectMapper LEITOR = new ObjectMapper();

    public static List<String> objetos(String resposta, String lista) {
        List<String> partes = new ArrayList<>();
        try {
            for (JsonNode objeto : LEITOR.readTree(resposta).path(lista)) {
                if (objeto.isObject()) {
                    partes.add(objeto.toString());
                }
            }
        } catch (JsonProcessingException e) {
            return new ArrayList<>();
        }
        return partes;
    }

    public static String campo(String objeto, String chave) {
        try {
            JsonNode valor = LEITOR.readTree(objeto).path(chave);
            return valor.isValueNode() && !valor.isNull() ? valor.asText() : "";
        } catch (JsonProcessingException e) {
            return "";
        }
    }
}
