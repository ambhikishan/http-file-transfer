package com.filesharing.http.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.core.io.support.PropertiesLoaderSupport;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.File;
import java.time.Duration;
import java.util.HashMap;
import java.util.Scanner;

record AuthRequest(String user, String password)
{

}

@RestController
public class HttpController {

    private static File file;
    static String basePath;

    static {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            basePath = "C:/";
        } else {
            // Linux / macOS
            basePath = "/";
        }
    }

    private static String pwd;
    @Autowired
    private PropertiesLoaderSupport propertiesLoaderSupport;

    {
        System.out.println("Set your server password");
        pwd = new Scanner(System.in).nextLine();
    }

    @Autowired
    private BCryptPasswordEncoder bCryptPasswordEncoder;

    @Autowired
    private HashMap<String, String> hashMap;

    @PostMapping("/")
    public Mono<ResponseEntity<?>> login(@RequestBody AuthRequest authRequest,@CookieValue(name = "token", required = false) String token) {
        if(bCryptPasswordEncoder.matches(pwd,token))
        {
            return Mono.just(ResponseEntity.ok().build());
        }

        if ("root".equals(authRequest.user()) && pwd.equals(authRequest.password()))
        {


            ResponseCookie cookie = ResponseCookie.from("token", bCryptPasswordEncoder.encode(pwd))
                    .httpOnly(true)             // Prevents JavaScript access (XSS protection)
                    .path("/")                  // Available across the entire app
                    .maxAge(Duration.ofDays(1))
                    .secure(false)              // Sends only over HTTPS (set false for local HTTP testing)
                    .sameSite("Lax")            // CSRF protection ("Strict", "Lax", or "None")
                    .build();
            return Mono.just(ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString()).build());
        }
        else
        {
            System.out.println("Received user=[" + authRequest.user() + "], password=[" + authRequest.password() + "], expected pwd=[" + pwd + "]");
            return Mono.just(ResponseEntity.badRequest().build());
        }
    }



    @GetMapping("/")
    public Mono<ResponseEntity<?>> fileExploreNnDownload(@RequestParam(value = "path",required = false , defaultValue = "") String filePath,
    @CookieValue(name = "token") String token)
    {
        if(!bCryptPasswordEncoder.matches(pwd,token)||token == null)
        {
            System.out.println("Token Expired or Relogin");

            return Mono.just(ResponseEntity.badRequest().body("Login First"));
        }
        if(filePath.equals(""))
        {
            file = new File(basePath);
            return Mono.just(ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(file.listFiles()));
        }
        else
        {
            file = new File(filePath);

            if(file.isDirectory()) {
                return Mono.just(ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(file.listFiles()));
            }
            else
            {
              
                Resource resource = new FileSystemResource(file.getPath());


                return Mono.just(ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename="+file.getName())
                        .body(resource));
            }



        }

    }
}
