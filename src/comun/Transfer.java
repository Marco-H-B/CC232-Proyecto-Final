/*
 * CC-232 G02 - Registro de una transferencia (común a los módulos A, B y C).
 *
 * Contrato: id > 0, tick >= 0, monto en céntimos (long, sin decimales).
 * La identidad es el id. Dos filas con el mismo id y el mismo contenido son un
 * reenvío (se cuentan una vez); con contenido distinto son un conflicto.
 * El campo row (número de fila en el archivo) no forma parte del contenido.
 */
public class Transfer {
    final int id;
    final int tick;
    final int source;        // id de la cuenta de origen
    final int destination;   // id de la cuenta de destino
    final long amountCents;
    final int row;           // fila de origen en tx.csv (-1 si no viene de archivo)

    Transfer(int id, int tick, int source, int destination, long amountCents) {
        this(id, tick, source, destination, amountCents, -1);
    }

    Transfer(int id, int tick, int source, int destination, long amountCents, int row) {
        this.id = id;
        this.tick = tick;
        this.source = source;
        this.destination = destination;
        this.amountCents = amountCents;
        this.row = row;
    }

    // Igualdad de contenido: decide entre reenvío y conflicto.
    boolean sameContent(Transfer other) {
        return id == other.id && tick == other.tick && source == other.source
                && destination == other.destination && amountCents == other.amountCents;
    }

    boolean involves(int account) {
        return source == account || destination == account;
    }

    String toCsv() {
        return id + "," + tick + "," + source + "," + destination + "," + amountCents;
    }

    @Override
    public String toString() {
        return "tx" + id + "(t=" + tick + ", " + source + "->" + destination + ", " + amountCents + ")";
    }
}
