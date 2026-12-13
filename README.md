# 🧠 Ollama Plugin for Minecraft

A Minecraft Paper plugin that provides an API wrapper for [Ollama](https://ollama.com), enabling players and other plugins to interact with large language models directly from within the game.

## Server

The public xpfarm.org Minecraft server is `play.xpfarm.org` — Java Edition and, via Geyser and
Floodgate, Bedrock Edition. Whether this plugin is enabled there is a deployment question, not a
property of this repository: it ships `enabled: false` and does nothing until an operator turns it
on and points it at a reachable Ollama endpoint.

Project home: <https://xpfarm.org>

## Features

### 🎮 Player Commands
- `/ollama say <prompt>` - Generate text using Ollama
- `/ollama code <prompt>` - Generate code with syntax highlighting
- `/ollama run <prompt>` - Generate a Minecraft command; nothing runs until you confirm it
- `/ollama confirm` / `/ollama cancel` - Run or discard the generated command (expires after 60 s)
- `/ollama chat <message>` - Chat with a session that remembers recent messages
- `/ollama chat exit` - End the chat session
- `/ollama version` - Show plugin version and model info

### 🦙 Llama Companion
- `/llama recipe` - Show the crafting recipe (useful on Bedrock, where custom recipes are absent from the recipe book)
- `/llama ask <message>` - Talk to your companion in chat
- `/llama dismiss` - Send your companion back to its charm (stand near it; it must be loaded)
- `/llama dismiss abandon` - Release a companion you can't reach; no charm is returned
- `/llama give [player]` - Give a summon charm (op only)

### 🔧 Admin Commands
- `/ollama status` - Show plugin and API status
- `/ollama reload` - Reload configuration
- `/ollama test` - Test API connection
- `/ollama debug <on|off>` - Toggle debug mode

### 🛠️ Developer API
- Simple Java API for text generation
- Chat completion support
- Event-driven architecture
- Context-aware responses using player activity logs
- Async processing with callbacks

## Llama Companion

Craft a llama companion from vanilla ingredients and it follows you, survives being knocked out,
and can hold a conversation.

- **Craft it.** The recipe is white wool, lead, hay bale, and gold ingot — reachable in the first
  hour or two, no nether trip. `/llama recipe` prints the shape. Place the summon charm and a llama
  bound to you appears. One companion per player.
- **It follows you.** Across chunk boundaries and through nether portals, teleporting to catch up if
  it falls too far behind.
- **It talks.** Right-click it to open a dialog, or use `/llama ask <message>`. It has its own
  personality and can see **only your own** state — your inventory, armor, hands, health, biome,
  dimension, and time of day. It never sees other players and never reads anyone's chat history. If
  it suggests a command, that command appears as click-to-prefill text; the plugin never runs it.
- **Downed, not dead.** At lethal damage it collapses and its summon charm returns to you instead of
  dying for good. Void damage teleports it back to you. `/kill` still removes it for admins.
- **It nudges you.** Deterministic, LLM-free reminders — a shield you're carrying but haven't
  equipped, no food, a tool about to break, no torches. Instant, and it cannot make things up.

**Conversation needs Ollama; everything else does not.** Crafting, following, downed recovery, and
nudges work even with `enabled: false` or the endpoint unreachable — only the conversation feature
degrades (the llama says it can't think right now). The companion is governed by its own
`companion.enabled` switch, independent of the top-level Ollama `enabled` flag.

**Bedrock note.** Custom recipes do not appear in the Bedrock recipe book, but hand-placing the
ingredients still crafts the charm because the Java server resolves the recipe — `/llama recipe`
mitigates the discoverability gap. The conversation dialog is a Paper Dialog that Geyser
auto-converts to a Bedrock form (no Geyser, Floodgate, or Cumulus dependency). As everywhere on this
server, ViaVersion is required for Bedrock connectivity.

## Quick Start

### Prerequisites
- Java 25+
- Minecraft Paper 26.1.2+ (this is Minecraft Java **26.1** — Mojang moved to `YY.D[.H]` versioning
  in 2026 and 26.1 succeeded the 1.21 line)
- **ViaVersion — required, not optional.** Geyser emulates a Java 26.2 client against a 26.1.2
  server, and ViaVersion is what bridges that gap. It is declared as `softdepend` for load ordering
  only; Bedrock players cannot connect without it installed.
- [Ollama](https://ollama.com) running and reachable, if you want generation

### Installation

1. **Install Ollama**:
   ```bash
   # Install Ollama
   curl -fsSL https://ollama.com/install.sh | sh
   
   # Start Ollama server
   ollama serve
   
   # Pull a model
   ollama pull llama3.2
   ```

2. **Build the plugin**:
   ```bash
   git clone https://github.com/carmelosantana/minecraft-ollama.git
   cd minecraft-ollama
   make build
   ```

3. **Set up development server**:
   ```bash
   make setup
   make start
   ```

## Configuration

The plugin is configured via `config.yml`:

```yaml
# Ollama API Settings
api:
  endpoint: "http://localhost:11434"
  model: "llama3.2"
  timeout: 30
  temperature: 0.7

# Chat Settings
chat:
  max_history: 10        # messages kept per session; older ones are dropped
  session_timeout: 30

# Command Execution
commands:
  enable_execution: false
  allowed_commands: []   # empty = anything not blocked; names match without "/" or "minecraft:"
  blocked_commands:
    - "stop"
    - "op"
    - "ban"

# Performance
performance:
  max_concurrent_requests: 1
  rate_limit: 10         # requests per minute per player; 0 disables
  max_queued_requests: 16

# Size limits
limits:
  max_prompt_chars: 1000
  max_response_chars: 4000

# Debug
debug:
  enabled: false
```

### Concurrency

`performance.max_concurrent_requests` defaults to `1`, matching Ollama's own `OLLAMA_NUM_PARALLEL`
default. Raise both together or neither: an already-loaded Ollama model does not reject surplus
requests, it blocks them on an internal semaphore indefinitely, so a higher client-side limit
converts "refused immediately" into "stalled until `api.timeout` fires". Requests beyond the limit
get an immediate message instead of a hang. Changing this value takes effect on server restart, not
on `/ollama reload`.

### Command execution safety

`/ollama run` never executes model output directly. The generated command is checked, shown to you,
and held until **you** run `/ollama confirm` (or click **[Run it]**) within 60 seconds; it then runs
as you, with your permissions. The check strips a leading `/` and any namespace (`minecraft:op` is
treated as `op`), refuses multi-line output, applies `commands.allowed_commands` when it is not
empty, and refuses `commands.blocked_commands` plus a built-in list that is always blocked (`op`,
`deop`, `stop`, `restart`, `reload`, `execute`, `sudo`, `whitelist`, permission plugins, and the
plugin's own commands). `commands.require_confirmation: false` is ignored since 0.4.1.

### Rate limits and logging

Each player gets `performance.rate_limit` Ollama requests per minute (burst up to the limit). When
`performance.max_queued_requests` requests are already waiting, new ones are refused with a "busy"
message. The startup log and `/ollama status` show the endpoint with any credentials and query
values replaced by `***`, and debug logs record only request metadata (model, sizes, timings),
never prompt or reply text.

## Usage Examples

### Player Commands

```
/ollama say Write a creative story about a dragon
/ollama code Create a function to calculate fibonacci numbers
/ollama run Give me a diamond sword
/ollama chat What should I build next?
/ollama chat exit
```

### Developer API

```java
// Simple text generation
OllamaAPI.generate("Hello, world!", response -> {
    if (!response.hasError()) {
        player.sendMessage(response.getResponse());
    }
});

// Chat completion
List<ChatMessage> messages = List.of(
    ChatMessage.user("How do I build a redstone clock?")
);

OllamaAPI.chat(messages, response -> {
    String reply = response.getContent();
    player.sendMessage(reply);
});

// Context-aware generation
OllamaAPI.generateWithContext("Help me with what I'm doing", player, response -> {
    // Uses recent player activity as context
    player.sendMessage(response.getResponse());
});
```

### Event Handling

```java
@EventHandler
public void onOllamaResponse(OllamaResponseEvent event) {
    Player player = event.getPlayer();
    GenerateResponse response = (GenerateResponse) event.getResponse();
    
    // Custom handling of Ollama responses
    if (response.getTokensPerSecond() > 50) {
        player.sendMessage("That was a fast response!");
    }
}
```

## Development

### Building

```bash
# Build plugin
make build

# Run tests
make test

# Development cycle (build + install + restart)
make dev

# Format code
make format
```

### Docker Testing

```bash
# Build and test in Docker
make docker-test

# View logs
docker-compose logs -f
```

### Debugging

```bash
# Interactive debug script
make debug

# Check status
make status

# View logs
make logs
```

## API Reference

### Core Classes

#### `OllamaAPI`
Main API class for interacting with Ollama.

**Methods:**
- `generate(String prompt, Consumer<GenerateResponse> callback)`
- `chat(List<ChatMessage> messages, Consumer<ChatResponse> callback)`
- `generateWithContext(String prompt, Player player, Consumer<GenerateResponse> callback)`
- `testConnection(BiConsumer<Boolean, String> callback)`

#### `ChatMessage`
Represents a chat message in a conversation.

**Static Methods:**
- `ChatMessage.user(String content)`
- `ChatMessage.assistant(String content)`
- `ChatMessage.system(String content)`

#### `GenerateResponse`
Response from text generation.

**Methods:**
- `getResponse()` - Get generated text
- `hasError()` - Check for errors
- `getTokensPerSecond()` - Get performance metrics

### Events

#### `OllamaRequestEvent`
Fired when a request is made to Ollama. Can be cancelled.

#### `OllamaResponseEvent`
Fired when a response is received from Ollama.

### Permissions

- `ollama.use` - Basic plugin usage (default: true)
- `ollama.generate` - Text generation (default: true)
- `ollama.code` - Code generation (default: true)
- `ollama.chat` - Chat interactions (default: true)
- `ollama.run` - Command execution (default: op)
- `ollama.admin` - Admin commands (default: op)
- `ollama.debug` - Debug commands (default: op)

## Integration Examples

### Other Plugin Integration

```java
// Get the Ollama API instance
OllamaPlugin ollamaPlugin = (OllamaPlugin) Bukkit.getPluginManager().getPlugin("Ollama");
OllamaAPI api = ollamaPlugin.getOllamaAPI();

// Use in your plugin
api.generate("Generate a quest for my RPG plugin", response -> {
    // Handle the generated quest
});
```

### Custom Context Provider

```java
@EventHandler
public void onOllamaRequest(OllamaRequestEvent event) {
    if (event.getRequest() instanceof GenerateRequest) {
        GenerateRequest request = (GenerateRequest) event.getRequest();
        
        // Add custom context
        String customContext = "Player is in region: " + getPlayerRegion(event.getPlayer());
        request.setSystem(customContext);
    }
}
```

## Performance Considerations

- **Rate Limiting**: Configurable per-player rate limits
- **Caching**: Optional response caching
- **Async Processing**: All API calls are asynchronous
- **Connection Pooling**: Reuses HTTP connections
- **Resource Management**: Automatic cleanup of expired sessions

## Troubleshooting

### Common Issues

1. **Plugin not loading**:
   - Check Java version (requires 21+)
   - Verify Paper version (requires 26.1.2+)
   - Check server logs for errors

2. **Ollama not responding**:
   - Ensure Ollama is running: `ollama serve`
   - Check endpoint configuration
   - Verify firewall settings

3. **Slow responses**:
   - Check system resources
   - Try a smaller model
   - Adjust temperature settings

### Debug Mode

Enable debug mode for detailed logging:

```bash
/ollama debug on
```

Or in config.yml:
```yaml
debug:
  enabled: true
  log_requests: true
  verbose_errors: true
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

Please follow the [development guidelines](CONTRIBUTING.md).

## License

This project is licensed under the [GNU Affero General Public License v3.0 or later](LICENSE).

## Support

- **Issues**: [GitHub Issues](https://github.com/carmelosantana/minecraft-ollama/issues)
- **Documentation**: [Wiki](https://github.com/carmelosantana/minecraft-ollama/wiki)
- **Maintainer**: [Carmelo Santana](https://github.com/carmelosantana)

## Credits

- **Ollama**: [ollama.com](https://ollama.com)
- **Paper**: [papermc.io](https://papermc.io)
- **Maintainer**: [Carmelo Santana](https://github.com/carmelosantana)

---

*Made with ❤️ by Carmelo Santana*
