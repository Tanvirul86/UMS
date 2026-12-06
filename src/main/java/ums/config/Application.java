package ums.config;

/*import ums.supplemental.Collective;
import edu.cmu.sphinx.api.Configuration;
import edu.cmu.sphinx.api.LiveSpeechRecognizer;
import edu.cmu.sphinx.api.SpeechResult;*/
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.io.IOException;

@SpringBootApplication
//@EnableCaching
@EntityScan("ums.model")
//@EnableAutoConfiguration
@EnableJpaRepositories(basePackages = {"ums.repo"})
@EnableTransactionManagement
@ComponentScan("ums")
public class Application extends SpringBootServletInitializer {

    public static void main(String[] args) throws Exception {
        try {
            //ConfigurableApplicationContext context = SpringApplication.run(Application.class, args);   //Was
            SpringApplication.run(Application.class, args); //New
        }catch (Exception exception){
//            System.out.println("Done Ha Ha..................");
        }

//        Environment environment = context.getBean(Environment.class);

        //region Voice Command
//        edu.cmu.sphinx.api.Configuration config = new Configuration();
//        config.setAcousticModelPath("resource:/edu/cmu/sphinx/models/en-us/en-us");
//        config.setDictionaryPath("src\\main\\resources\\static\\voice\\cm.dic");
//        config.setLanguageModelPath("src\\main\\resources\\static\\voice\\cm.lm");
//
//        LiveSpeechRecognizer speech = new LiveSpeechRecognizer(config);
//        speech.startRecognition(true);
//        SpeechResult speechResult = null;
//        while ((speechResult = speech.getResult()) != null){
//            String voiceCommand = speechResult.getHypothesis();
//            System.out.println("Voice: "+voiceCommand);
//        }
        //endregion


    }

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder){
        return builder.sources(Application.class);
    }
}