package ums.model;

import jakarta.persistence.*;
import ums.service.DailyOrderService;

/** One numbered paragraph (ক্রমিক) of a daily order: serial, underlined heading and body text. */
@Entity
@Table(name = "daily_order_para")
public class DailyOrderPara {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private DailyOrder order;

    @Column(name = "seq", nullable = false)
    private int seq;

    @Column(name = "serial_no", length = 20)
    private String serialNo;

    @Column(name = "heading", length = 300)
    private String heading;

    @Lob
    @Column(name = "body", columnDefinition = "TEXT")
    private String body;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public DailyOrder getOrder() { return order; }
    public void setOrder(DailyOrder order) { this.order = order; }

    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }

    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

    public String getHeading() { return heading; }
    public void setHeading(String heading) { this.heading = heading; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    /** The body as safe HTML: text lines, and lines starting with "|" as a table (first row = header). */
    public String getBodyHtml() { return DailyOrderService.bodyHtml(body); }

    public String getSerialLabel() { return DailyOrderService.bn(serialNo); }
}
