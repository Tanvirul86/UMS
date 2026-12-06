package ums.controller.report;

import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JasperPrint;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import ums.config.ConfigAuth;
//import rfid.model.Formation;
//import rfid.model.PersonalInformation;
//import rfid.model.SpouseInformation;
//import rfid.model.User;
//import rfid.service.FormationService;
//import rfid.service.PersonalInformationService;
//import rfid.service.PrefixIdentificationService;
//import rfid.service.UserService;
import ums.supplemental.Collective;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.io.File;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.ParseException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Created by Chowdhury Muhammad Mehdi Hasan on 23-Feb-2019.
 * Mobile: +88 01711972985
 * Email: mehdi.uiu@gmail.com
 * Skype: cm_mehdi
 */

@Controller
@RequestMapping("report")
public class ReportRedirectController extends Collective {
    @Autowired
    private ApplicationContext applicationContext;

//    @Autowired
//    private SaleService saleService;
//
//    @PreAuthorize("@userAuthorizationService.isAccess('report/invoiceList','VIEW')")
//    @GetMapping(value = "/invoiceList")
//    public String PrintingList(Model model, HttpSession session) {
//        try {
//            model.addAttribute("InvoiceList", new Sale());
//            return "report/index";
//        } catch (Exception e) {
//            Message(e.getCause().getCause().getMessage(),true,model);
//            return "print/cardPrintingList";
//        }
//    }
//
//    @PreAuthorize("@userAuthorizationService.isAccess('report/search','VIEW')")
//    @PostMapping(value = "/search")
//    public String List(@ModelAttribute("Sale") Sale sale, Model model, HttpSession session) {
//        try {
//            model.addAttribute("InvoiceList", this.saleService.findByInvoiceNo(sale.getInvoiceNo()));
//            return "report/index";
//        } catch (Exception e) {
//            Message(e.getCause().getCause().getMessage(),true,model);
//            return "report/index";
//        }
//    }
//
//    @PreAuthorize("@userAuthorizationService.isAccess('report/zReport','VIEW')")
//    @GetMapping(value = "/zReport")
//    public String ZReport(Model model, HttpSession session) {
//        return "report/zreport";
//    }

}