package pe.edu.upeu.megafarma.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import pe.edu.upeu.megafarma.dto.inventario.EntradaRequestDTO;
import pe.edu.upeu.megafarma.service.InventarioService;
import pe.edu.upeu.megafarma.service.AuditoriaService;

@RestController
@RequestMapping("/api/v1/compras")
public class CompraController {
    private final JdbcTemplate db;
    private final InventarioService inventario;
    private final AuditoriaService auditoria;

    public CompraController(JdbcTemplate db, InventarioService inventario,
                            AuditoriaService auditoria) {
        this.db = db;
        this.inventario = inventario;
        this.auditoria = auditoria;
    }

    public record Recepcion(@NotBlank @Size(max=120) String proveedor,
            @NotBlank @Size(max=80) String factura, @NotEmpty List<@NotNull @Valid EntradaRequestDTO> lineas) {}
    public record Pago(@NotNull UUID clave, @NotNull @DecimalMin("0.01") @Digits(integer=14,fraction=2) BigDecimal importe,
            @NotNull @Pattern(regexp="Efectivo|Transferencia|Tarjeta|Yape|Plin") String metodo,
            @NotNull @Size(max=100) String referencia) {}

    @PostMapping
    @Transactional
    public void recibir(@Valid @RequestBody Recepcion compra) {
        BigDecimal total = BigDecimal.ZERO;
        for (var linea : compra.lineas()) {
            var costo = linea.getPrecioCompra();
            if (costo == null || costo.signum() <= 0 || costo.scale() > 2)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Costo unitario inválido");
            total = total.add(costo.multiply(BigDecimal.valueOf(linea.getCantidad())));
        }
        String proveedor = compra.proveedor().strip().toUpperCase(Locale.ROOT);
        String factura = compra.factura().strip().toUpperCase(Locale.ROOT);
        if (db.queryForObject("select count(*) from compra where proveedor=? and factura=?", Long.class, proveedor, factura)>0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Factura ya registrada");
        db.update("insert into compra(proveedor,factura,total) values(?,?,?)", proveedor, factura, total);
        Long id = db.queryForObject("select id from compra where proveedor=? and factura=?",Long.class,proveedor,factura);
        for (var linea : compra.lineas()) {
            linea.setClaveIdempotencia(UUID.randomUUID().toString());
            var lote = inventario.registrarEntrada(linea);
            db.update("insert into compra_linea(compra_id,producto,lote,vencimiento,cantidad,costo) values(?,?,?,?,?,?)",
                id,lote.getProductoNombre(),linea.getNumeroLote(),linea.getFechaVencimiento(),linea.getCantidad(),linea.getPrecioCompra());
            auditoria.registrarEnTransaccion(
                    "COMPRA_REGISTRADA",
                    "Compra #" + id + " | Factura " + factura + " | S/ " + total.toPlainString()
            );
        }
    }

    @GetMapping
    public List<Map<String,Object>> compras() {
        return db.queryForList("select c.*, coalesce((select sum(p.importe) from compra_pago p where p.compra_id=c.id),0) pagado from compra c order by c.id desc");
    }

    @GetMapping("/{id}/lineas")
    public List<Map<String,Object>> lineas(@PathVariable long id) {
        return db.queryForList("select producto,lote,vencimiento,cantidad,costo from compra_linea where compra_id=?", id);
    }

    @GetMapping("/{id}/pagos")
    public List<Map<String,Object>> pagos(@PathVariable long id) {
        return db.queryForList("select fecha,metodo,referencia,importe from compra_pago where compra_id=? order by fecha,clave",id);
    }

    @PostMapping("/{id}/pagos")
    @Transactional
    public void pagar(@PathVariable long id, @Valid @RequestBody Pago pago) {
        var totales = db.queryForList("select total from compra where id=? for update", BigDecimal.class,id);
        if (totales.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (db.queryForObject("select count(*) from compra_pago where compra_id=? and clave=?",Long.class,id,pago.clave())>0) return;
        var pagado = db.queryForObject("select coalesce(sum(importe),0) from compra_pago where compra_id=?",BigDecimal.class,id);
        if (pago.importe().compareTo(totales.get(0).subtract(pagado))>0 || (!pago.metodo().equals("Efectivo") && pago.referencia().isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Verifique el saldo y la referencia del pago");
        db.update("insert into compra_pago(clave,compra_id,importe,metodo,referencia) values(?,?,?,?,?)",
            pago.clave(),id,pago.importe(),pago.metodo(),pago.referencia().strip());
        String numeroFactura = db.queryForObject(
                "select factura from compra where id=?", String.class, id
        );
        auditoria.registrarEnTransaccion(
                "PAGO_PROVEEDOR_REGISTRADO",
                "Compra #" + id + " | Factura " + numeroFactura
                        + " | S/ " + pago.importe().toPlainString() + " | " + pago.metodo()
        );
    }
}
