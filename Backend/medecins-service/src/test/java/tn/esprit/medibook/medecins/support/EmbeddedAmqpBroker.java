package tn.esprit.medibook.medecins.support;

import org.apache.qpid.server.SystemLauncher;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.HashMap;
import java.util.Map;

/** Broker AMQP 0-9-1 (protocole de RabbitMQ) embarqué : Apache Qpid Broker-J, en mémoire. */
public final class EmbeddedAmqpBroker {

    private static Integer port;

    private EmbeddedAmqpBroker() {
    }

    public static synchronized int port() {
        if (port == null) {
            try (ServerSocket s = new ServerSocket(0)) {
                port = s.getLocalPort();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            try {
                SystemLauncher launcher = new SystemLauncher();
                Map<String, Object> attributs = new HashMap<>();
                attributs.put("type", "Memory");
                attributs.put("initialConfigurationLocation",
                        EmbeddedAmqpBroker.class.getResource("/qpid-config.json").toExternalForm());
                attributs.put("startupLoggedToSystemOut", false);
                attributs.put("context", Map.of("qpid.amqp_port", String.valueOf(port),
                        "qpid.work_dir", System.getProperty("java.io.tmpdir") + "/qpid-medibook-" + port));
                launcher.startup(attributs);
                Runtime.getRuntime().addShutdownHook(new Thread(launcher::shutdown));
            } catch (Exception e) {
                throw new IllegalStateException("Démarrage du broker embarqué impossible", e);
            }
        }
        return port;
    }
}
