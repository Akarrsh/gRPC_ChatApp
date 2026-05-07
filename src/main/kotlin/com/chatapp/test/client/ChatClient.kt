package com.chatapp.test.client

import com.chatapp.test.ChatMessage
import com.chatapp.test.ChatServiceGrpcKt
import io.grpc.ManagedChannelBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

fun main(args: Array<String>): Unit = runBlocking {
    val sender = args.getOrNull(0) ?: "anon"
    val host = System.getenv("CHAT_HOST") ?: "localhost"
    val port = (System.getenv("CHAT_PORT") ?: "9090").toInt()

    val channel = ManagedChannelBuilder.forAddress(host, port).usePlaintext().build()
    val stub = ChatServiceGrpcKt.ChatServiceCoroutineStub(channel)

    val outgoing = Channel<ChatMessage>(Channel.UNLIMITED)

    val receiver = launch {
        stub.chat(outgoing.consumeAsFlow()).collect { msg ->
            if (msg.sender != sender) {
                println("[${msg.sender}] ${msg.contents}")
            }
        }
    }

    println("Connected as '$sender'.")
    withContext(Dispatchers.IO) {
        val reader = System.`in`.bufferedReader()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) continue
            outgoing.send(
                ChatMessage.newBuilder()
                    .setSender(sender)
                    .setContents(line)
                    .build()
            )
        }
        outgoing.close()
    }

    receiver.join()
    channel.shutdownNow()
}
